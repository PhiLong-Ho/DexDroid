# DexDroid 0.21.0 release scope

The release adds independent split app rotation, per-launch orientation, named
app defaults, in-app workspace restore with saved pane choices and a resizable
touchpad pointer. It follows v0.20.0 and uses Android version code 54.

The [split change record](split-workflow.md) describes interaction and architecture
preflight. [Split architecture](../architecture/features/split-view.md) and
[workspace architecture](../architecture/features/workspace-shortcut.md) describe
the affected owners and lifecycles. The release version increment has no new
runtime boundary or migration beyond that feature work.

## Verification

The [Android 11 verification record](../../testresults/0.21.0/verification/summary.md)
identifies the APK pair for each suite on the physical Black Shark 4 and
1920 × 1200 monitor. It records the current scoped reruns, relevant earlier
outcomes, local archive, host checks, and representative visual evidence.

The [Android 16 hardware report](../../testresults/0.20.0/split-workflow/android16-smoke/summary.md)
covers the development build before this version increment. The Android 16
automated test companion could not be installed. Publication requires the
architecture and final candidate reviews and successful hosted release checks.

## Verification follow-up

The initial Android 11 hardware input suite passed. Its phone UI suite stopped
at the fixed-delay programmatic scroll assertion. Native swipes on the same
Black Shark reached Reset monitor profile and kept Close visible. The acceptance
harness must use the real touch route, wait for the same Settings window and
observe the actual bottom before requiring that row. The emulator split suite
reached the injected secondary cleanup failure. The product emitted the safe
secondary diagnostic category, while the fixture expected the primary wording.
Acceptance must check the category corresponding to the injected helper and
reject the raw failure text. These corrections change test observations only.

The Android 11 idle check must observe the user-facing failure and sanitized
app-launch diagnostic from the rejected launch while confirming idle stays
usable (FR-005 and FR-019). The app catalog check must preserve each editor's
distinct query and its exact fixture result during cold discovery and refresh
(FR-026). The previous broad monitor query also matches the installed test
companion, which now has its own launcher activity. Use the companion's package
query and the input diagnostic's label query to distinguish the two results.
These fixture-only changes leave product boundaries and behavior unchanged.

The corrected idle run returned Android success with 709 passing assertions.
The host runner must classify a line explicitly reporting a passing assertion
independently of descriptive words in its label, while still rejecting failure
and crash output and requiring Android success. The split fullscreen gesture
fixture must observe the launcher page and settled animation together on the
main thread after the physical gesture. The earlier attempt captured the menu
open after its readiness assertion failed. Both corrections are local to
verification and retain the original product and input paths.

## Architecture review follow-up

The first release architecture review found a deferred pane-orientation reset
could be lost when task departure arrived before Close completion. The first
observation changes occupancy while the service is busy. A later duplicate
can bypass reconciliation after the busy period ends. FR-033 requires the
same departure behavior when launch or display work overlaps, while preserving
the other pane. The corrective acceptance will force the task event before the
operation finishes and observe native pane bounds after it settles.

Scoped corrective architecture review `/root/orientation_recovery_arch`
approved reusing the pane-scoped resize and rollback, then resuming after
continuations and transaction completion. It also identified a preview that
could enter confirmation before rejecting a pane resize, and a required reset
that could be ignored when its native surface was unavailable. Both follow the
same transaction contract. A confirmed departure invalidates its prior owner;
an unavailable observation leaves that owner intact.

The corrected app and instrumentation compiled. `qualityCheck` passed all 322
JVM tests, and the updated split sequence rendered successfully. After WAT
resolved the resumed caller and approved the install, the corrected build
passed all 12 suites on the same signed app and test companion. Split passed
the forced early Close callback, neighboring app ownership, and both concurrent
preview rejection scenarios. The Profiles suite passed its normal preview flows.

The next architecture review by `/root/release_021_corrected_arch` found that
package name alone did not identify app ownership across an observed departure
and return during resize.
The reviewer approved capturing the pane's confirmed app transition before a
live rotation or launch preparation, preserving that identity through child
navigation or unavailable observations, and checking it again before restoring
the previous app's orientation after a failed launch. A confirmed new launch
can establish its own ownership. Split acceptance will force these event orders
before real native resizing completes. The final Android 11 split suite passed
all of these transition checks, including the stale chooser.

The review also traced the phone Swipe path across distinct split app profiles.
The selected app must own the whole scroll gesture. If the pointer is over the
other pane, Swipe starts at the selected app's content center while retaining
the original point for shell hit testing. Direct divider interaction stays
available. The regression exercises different app profiles with the pointer
resting over the neighbor. The scoped architecture and interaction review by
`/root/scroll_app_preflight` approved preserving the selected-app contract.
That candidate's Split suite passed its native selected-app Swipe, speed,
held-contact cancellation and fresh-gesture assertions. All 12 suites passed
on its exact Android 11 APKs. The updated architecture sequences rendered and
host checks passed again.

A later release review found that a rotated selection could still drop the
phone Wheel gesture when the pointer was over the other pane. Wheel and Swipe
must share the same selected-app anchor. The selected pane's own fitted bars
continue to reject input. The shell receives first access at the actual
pointer position, and physical wheel input keeps its native axes.
The selected-pane bar check precedes divider anchoring, and switching panes
retires a held Wheel gesture even when selection returns before the next event.

The first device run of this correction passed the other ten standard suites.
Its rotated Wheel fixture counted events only at a scroll view. The failure
capture places the expected fitted center on the fixture button. The acceptance
now observes the application's native Wheel dispatch, including coordinates and
axis values, without changing how its views handle events.

The updated fixture confirmed the rotated Wheel position and axis, rejected
Wheel in the fitted bar, and verified that returning to the selected pane did
not revive a held gesture. That attempt later failed the existing delayed Stop
foreground assertion. The app's safe diagnostic recorded a shell focus request.
The same Stop assertion failed again on identical APKs; workspace restore passed.
Android's task snapshot showed the phone controller as visible while the
captured phone surface was black. Acceptance samples the actual controller
window on its owning thread and preserves Android display/window focus fields
on failure. These observations retain the controller foreground requirement.

The diagnostic rerun reproduced the Stop failure on the current app APK. The
original controller was alive and attached on display 0, but WindowManager
reported no focused window, and its surface remained hidden. The scoped review
by `/root/stop_focus_preflight` approved the bounded diagnostics and found that
the existing task-front request and input transaction barrier do not confirm
window visibility or focus. The exact cause and a production correction remain
open. This failure blocks release pending a passing regression on the current
candidate.

The previously passing APK and its matching companion passed Split again on the
same Black Shark and monitor. This control run confirms the phone could complete
the delayed Stop scenario during the investigation. The current APK with that
same companion reached the reader handoff but the companion dereferenced its
idle button before it could confirm the view. That run did not reach Stop. The
handoff assertion waits for the actual visible idle button on its UI thread.

The architecture preflight scoped a local Android 11 experiment to one change
in the existing task-front request. It supplies zero animation resources using
the existing shell context, without changing the task identity, owner checks,
cleanup or Stop acceptance. Android can discard these options for an already
resumed activity. A build with this probe is diagnostic and requires separate
verification before adoption.

The experimental APK passed Split on Android 11, including the original
delayed Stop assertion and the new native Wheel assertions. The application
recorded custom requests during the run. WindowManager's use of those options
for the delayed Stop remains unverified. The comparison
uses the same test companion with the regular APK.

With that identical companion the regular APK reproduced the delayed Stop
failure. The original controller was alive and attached while Android reported
no focused phone window. `/root/stop_focus_preflight` approved adopting the
Android 11 task-return animation options after this comparison, subject to
strict Android 11 reruns and a separate frozen release review. The primary
helper keeps fixed options across cleanup and uses its existing shell context.
The same request is used before Developer Mode shutdown. The task, owner and
cleanup checks run before each request. Newer Android versions use basic options.

The production-enabled candidate passed the focused Split suite on the Black
Shark (`20261208T173224.031161Z`). Both displays were removed, the original
controller regained focus after the deliberately delayed cleanup, and Settings
worked. The author inspected the stopped phone and the orientation menus on
the phone and monitor. Host quality checks, debug build, local release
APK and AAB builds, and the tooling suite passed. One tooling case was skipped
because Windows denied symlink creation.

The full run stopped at the single-view UI acceptance. The regular APK with
the same test companion also missed the original controller's focus deadline.
The later Android snapshot identified the original task and rendered controller.
A local visibility probe confirmed that the same window could regain client
focus. The native Chrome driver passed three 15-second idle focus cycles on
the exact production-enabled APK outside app instrumentation. The independent
app fixture comparison keeps the delayed cleanup and existing-controller
assertions while using an exported activity from the separate test package.

The independent fixture occupied the original desktop display and passed the
same delayed Single Stop assertion with the exact app APK (`20261208T174841.894790Z`).
The original same-process synthetic attempt remains in the archive. The scope
acceptance now places a known non-controller debug task on the phone and checks
that the helper rejects it and preserves focus. This check runs after the
existing-controller Stop and Settings assertions.

The final companion passed Input and UI on the candidate APK. The first Monitor
attempt had no launcher row after its fixed wait. The same APK pair passed the
row assertion and the Monitor suite on retry. The verification summary retains
both attempts.

On the same final APK pair, Child failed twice at the first direct monitor tap
after the foreground fixture moved to the phone. The remaining app's frame and
task were visible, and DexDroid received the tap on the physical host. The
remaining app recorded no matching touch callbacks. The scoped architecture
review by `/root/child_contact_preflight` approved collecting window eligibility
without changing the one-contact requirement. This handoff remains a release
blocker pending verified native delivery.

Every other standard Android 11 suite passed on the final APK pair, including
strict Split Stop. Workspace restore and the non-destructive Developer Mode
suite also passed. The three native Chrome cycles reused one Chrome task on the
same app APK.

In the private Child diagnostic (`20261208T181213.679812Z`), the remaining
window passed an additional Android input-window query and the one native tap
then reached it. The regular app APK with the final companion passed the
unchanged scenario (`20261208T181957.094715Z`). After restoring the current APK,
the same unchanged scenario failed again (`20261208T182345.184175Z`). The
diagnostic adds time before the tap, so it cannot clear the release gate. The
timing clue leaves the precise dispatch failure unresolved.

The Android 16 emulator created a desktop with the same build payloads and
emulator-compatible debug signatures. Its UI smoke stopped while waiting for
Settings to accept a physical swipe (`20261208T182508.421033Z`), before its
delayed Stop case. DexDroid 0.21.0 remains unpublished.

## Android 11 first-contact repair

The matched diagnostic and source inspection point to a gap between the
rendered frame and input dispatch readiness. `/root/child_fix_arch` approved a
read-only, bounded admission check in the existing Android 11 Single relay.
The Split and keyboard paths can request native focus and therefore use their
own existing admission logic. Android's waited injection mode can block the
shared worker for up to 30 seconds. The Single relay keeps asynchronous submission.
[Android 11 input injection](https://github.com/aosp-mirror/platform_frameworks_base/blob/android-11.0.0_r48/services/core/java/com/android/server/input/InputManagerService.java#L608)

| Interaction | Expected behavior | Acceptance |
| --- | --- | --- |
| Phone handoff and a new monitor touch | The original DOWN reaches the exact remaining task once its native window is ready. The same visible phone task remains Android's focused app for display 0. | Strict Child with the same touch timing, all rotations, and Fit. |
| Same package returns or the top task changes while waiting | Each DOWN checks current ownership. A changed target or timeout suppresses the rest of that contact. | Native input regression plus exact-window host cases. |
| Rotate, cancel, Split, or Stop | Keep existing mapping and cancellation. Queued work cannot reach a replacement display. | Input and Split suites on the repaired payload. |

The Black Shark delivered the original DOWN and UP once at the expected
coordinates (`20261209T114019.919544Z`). The first new oracle expected a phone
window even when Android grants current input focus to the monitor. The scoped
review approved checking the original visible phone task and display 0's
focused app. An explicitly null current phone window is allowed during this
cross-display touch. The completed Child rerun is required.
[Android 11 window focus](https://github.com/aosp-mirror/platform_frameworks_base/blob/android-11.0.0_r48/services/core/java/com/android/server/wm/DisplayContent.java#L2942)

Review also identified that a native window title can be set by the app. The
final check uses the eligible window's display and UID with the exact visible
top task, component and UID checked on both sides of the observation. The host
case covers a custom title, mismatched UID and incomplete dispatcher output.

The strict Child check passed on the final app and companion on the same Black
Shark (`20261209T114554.020544Z`). The remaining app received one complete tap
at the original coordinates. Android kept the exact prior task as the focused
app for display 0 while its current window was null during monitor focus. The
host-to-fixture DOWN log timestamps were 28 ms apart for this one handoff tap.
Three Input-suite samples measured 23, 49 and 28 ms on the same build. These
counts and timings describe the test fixture.

Input, UI, and Monitor passed on the repaired app and companion. This covers
normal direct monitor touch, multi-touch and Fit, Single Stop, the phone
controller, and the monitor menu paths. The Android 11 emulator passed the
earlier APK's Child baseline, so the physical Black Shark checks are the
acceptance evidence for the observed handoff failure.

Split, Keyboard, Idle, Protected, and three native Chrome Stop cycles passed
on the repaired app. The latter ran without app instrumentation and retained
phone focus for 15 seconds per reuse cycle. The verification table distinguishes
the current Input/UI/Monitor/Keyboard/Idle/Child/Protected/Split runs from the
earlier icon, profile, catalog, workspace and debugging passes outside this
input change. Host quality passed 323 JVM cases. Tooling passed 211 cases and
skipped the Windows symlink test. Local release APK and AAB assembly passed.
Current phone and emulator data stays in the private archive. This scope leaves
broader Android 11 OEM coverage and native custom-title app testing open.

The frozen review by `/root/release_021_handoff_arch` found two risks in the
first repair. A different task's native window could qualify under a shared
UID. A timed Android dump could also leave the local process or its pipe
holding the serial worker. The correction joins dispatcher and WindowManager
records for the exact original native window and task. It uses a local process
timeout and discards a queued contact whose original DOWN budget has expired.
The earlier hardware results above describe the first repair. Runtime results
for this correction are recorded separately.

The exact-window repair passed the original Child handoff on the physical Black
Shark (`20261209T121902.594342Z`, 326 assertions). The app remaining on the monitor
received the first contact once, at the mapped center, while display 0 kept the
same visible phone task. The same run deliberately held the worker past the
500 ms budget. The expired tap delivered no events, and the next fresh tap
delivered one complete contact. Host coverage rejects eligible windows belonging
to same-UID sibling tasks, ambiguous windows, and title text that resembles
dispatcher metadata. The timeout test confirms local process termination and
temporary file cleanup without an unbounded output-pipe read.

The exact-window APKs also passed the Android 11 Split suite
(`20261209T122028.472678Z`, 3,163 assertions), including native pane input,
selected-app wheel speed, and Stop returning to the existing controller after
the acceptance suite deliberately held the worker for more than 700 ms.

`spotlessApply`, `qualityCheck`, debug/instrumentation assembly and local release
APK/AAB assembly passed for the exact-window repair. The host JVM suite passed
325 cases. The tooling suite passed 211 cases with the existing Windows symlink
skip. The refreshed [input](../architecture/features/input-and-navigation.md)
and [launcher](../architecture/features/app-launcher.md) sequence diagrams rendered
successfully. The admission budget bounds local dump waiting and eligibility to
forward the contact. It does not measure touchscreen-to-render latency or bound
all framework calls. Other Android 11 ROMs, queue saturation coverage and a full
new-APK sweep of unaffected suites remain outside this scoped hardware rerun.

The first build with exact window ownership added a noticeable delay. Three
Input-suite host-to-fixture DOWN samples were 238, 249, and 230 ms. The Child
handoff sample was 371 ms. The next repair checks the subprocess exit in short
intervals within the same original contact budget. It retains the same timeout,
window ownership and input suppression rules. [Android Process source](https://android.googlesource.com/platform/libcore/+/fde5f03e29c3116562d44aeb3c0cf2ca4ca015bb/ojluni/src/main/java/java/lang/Process.java)

That app `099356faa981eb7af6d819b872a5bd28f8d06e4684a4f0858c70f94309c15b7e`
and companion `3ce1f8015db3331333918a06c097d7764313685b4dd191e494fadf25c3da90ad`
passed Child (`20261209T122948.951379Z`, 326 assertions) and Input
(`20261209T123035.315702Z`, 308 assertions) on the same Black Shark. Child
retained exact phone task ownership and rejected the expired contact. The
handoff tap reached the fixture in 198 ms, and the next fresh tap after the
expired contact took 70 ms. Three ordinary Input samples were 101, 117, and
137 ms. These are individual log samples from the monitor host DOWN to native
fixture dispatch, with no claim about rendering or other devices. Split uses
its separate readiness path, so its earlier result is retained with its own APK
identity. Host quality, release assembly and requirement mapping passed again.
That APK also completed three native Chrome Stop cycles
(`20261209T123141.148989Z-chrome-stop`). The existing phone controller retained
focus for 15 seconds on each cycle with no instrumentation attached.

The next frozen review by `/root/release_021_admission_arch` held publication.
The input timeout correctly rejected stale events, but shared cancellation could
still let an unexpired tap reach an app. The app now revokes queued contacts on
shared cancellation. For Android 11 Single, the helper rechecks a read-only
contact authorization after native readiness and immediately before DOWN.
After admission, a canceled continuation uses the last pointer set actually
submitted by the helper and sends CANCEL in place of a pending UP. A new normal
tap preserves earlier complete taps still in the queue. The appended Binder
method preserves existing transactions and the independent-focus relay path.

The next app `18766c48c51acd40cb72b47715776be708185e25552de130224c73dbb139cc24`
and companion `795138281223a79c762255141f519f8e4bdc7362b8bded4963b35f78fd07a5e8`
passed the physical Android 11 Child suite (`20261209T124446.199173Z`,
359 assertions). The original handoff tap arrived once. A separate gate held the
worker while a complete tap queued, and shared cancellation discarded it within
its original budget. The real shell helper also observed revocation after
readiness and dropped the contact. Two complete queued taps delivered separately.
An already-admitted DOWN received one CANCEL and no UP. The latest handoff
sample was 177 ms from the physical-host log entry to native fixture DOWN.
The matching Input suite (`20261209T124531.870746Z`, 308 assertions) passed,
including held direct touch, two-pointer pinch, Fit rejection and cancellation,
and a fresh tap after controller destruction. Three fixture dispatch samples were
95, 126, and 142 ms on that run.
That APK also passed three 15-second native Chrome Stop cycles
(`20261209T124637.660429Z-chrome-stop`) with the existing controller foreground.
The formatted host build, 325 JVM cases, local release APK/AAB assembly and
the revised diagram renders passed. The local Gradle builds loaded the existing
signing configuration automatically. Those artifacts remained local. The APK
and AAB content checks confirmed that both packages exclude development fixtures.

The subsequent read-only review by `/root/release_021_contact_arch` found an UP
could still pass the session worker before cancellation and reach the shell
after it. The original UP had cleared the session's held-contact reference, so
there was no fallback CANCEL in that ordering. The same authorization now goes
through the helper for DOWN and each continuation. An explicit CANCEL needs no
authorization. A rejected continuation retires the last admitted pointer set
once instead of sending the stale action. The original deadline applies to DOWN
only, so an authorized press can outlast the readiness budget.

The final signed development app `0e055cb44362b6a5863ba7ba9467b97f04d31d36af63b83832104926b37b75ba`
and companion `903a803df82a79c5933f37792aed3fb16f94f08c7f668fac1d0d1ab280fc0a60`
passed the physical Black Shark Child suite (`20261209T125551.484943Z`,
372 assertions). The held test contact lasted beyond the 500 ms DOWN deadline.
The helper verified UP was current, then independently observed cancellation
before dispatch with the test gate held. The app received one CANCEL and no UP,
and the next tap completed once. The original handoff measured 168 ms in this
run. The matching Input suite passed (`20261209T125639.927638Z`, 308 assertions),
including native pinch, Fit controls, cancellation and a fresh touch following
controller destruction. The three fixture dispatch samples were 104, 118, and
130 ms. Final local host checks included 325 JVM cases, debug/test APK assembly,
and release Kotlin compilation. The production packaging check remains in the
hosted release workflow.

The final app also passed three 15-second native Chrome Stop cycles
(`20261209T125746.041586Z-chrome-stop`) with the same phone controller foreground
and without instrumentation. The private verification table identifies the
earlier APK used for Split and other non-rerun suites.

## Architecture approval for the superseded candidate

Fresh read-only reviewer `/root/release_021_continuation_arch` approved v0.21.0,
version code 54, at `2026-12-09T13:04:26.617Z` with no blocking findings. The
published baseline was v0.20.0 at `e3abae6d5e38f483dc86ea34c82aac17f2e1c73f`.
The reviewer verified both the staged index and the pre-attestation tree
`62b9c7d4c6c585e0824bbc672154a3cdb933356b` against canonical digest
`0d6b8cb48793931c204084f14956ad485405f080980bd0fed30e4bf190afdeaa`.

The review covered the cumulative source and diagrams, scoped pane orientation
and rollback, workspace v1/v2 compatibility, and the controller-owner and
cleanup checks on Android 11 Stop. It verified exact dispatcher and
WindowManager ownership, the original DOWN deadline, and one memory-only Binder
authorization across the contact. A revoked continuation sends one CANCEL from
the last submitted pointers. The reviewer inspected the current input and
launcher diagrams against those paths.

The review checked the private archive bytes and member hashes, the 372 Child
and 308 Input assertions on the final Android 11 APK pair, and three native
Chrome Stop cycles on the final app. The 3,163-assertion Split pass retains its
earlier APK identity. Host quality, release Kotlin compilation, 325 JVM cases,
documentation, coverage mapping and the tracked privacy check passed. Broader
Android 11 OEMs, native custom window titles, queue saturation, broader latency,
a full device sweep on the final pair, and Android 16 delayed Stop stay unverified.
The hosted production packaging, report and evidence checks, and two fresh
final reviews remain required. [Hardware verification](../../testresults/0.21.0/verification/summary.md)

## Split launch follow-up

Final reviewer `/root/release_021_final_bravo` rejected the attested candidate
`4cef5d1df2d882dd1882c9f5a4ef7d2885d2be0ec0c5ae26956e677d1e454718`.
The launch could wait on input after the pane resize had committed. A confirmed
app departure and return during that wait could invalidate its orientation
without preventing the scheduled native launch. A fresh scoped architecture
review by `/root/split_owner_launch_preflight` approved rechecking the pane's
atomic ownership generation at the worker's dispatch decision. The new path
skips app start and task confirmation when the request was never sent, then
restores Follow pane and settles the request once. A valid dispatched launch may
advance its generation as Android reports the replacement app.

The added acceptance holds the launch at the post-fence decision after the
prepared geometry commits, then delivers confirmed departure and same-package
return. It checks that no launch reaches the native helper, the original and
neighbor tasks survive, the retired pane returns to Follow, and the request
reports a destination change once. New release review is required after checks.
The [Single and Split UI review](split-workflow.md#single-and-split-consistency-review)
records a separate outstanding user-facing issue for this release.

The first Android 11 Split run of this repair (`20261209T131632.071940Z`)
stopped at a native child Up assertion before reaching the new post-fence
case. The failure is retained independently from the earlier passing Split
APK. The final host quality checks, release Kotlin compilation and diagram
render passed. The same APK rerun (`20261209T131812.357188Z`) reached the native
navigation setup but inherited a synthetic child Activity from the prior
interruption. The instrumentation expects that fixture's parent at this point.
This attempt also stopped before the post-fence case. Stopping only the
instrumentation package cleared the retained fixture before the clean rerun
`20261209T132210.991905Z`.

The clean run passed all 3,173 Split assertions on app
`86e9619f654279186ee78c0a62b617209d100fe18b81ac9db0a984ee79f08897` and companion
`54dc9c0a226017ac89d54abcd3d5ca3c45c130790924984f39585893687ef3e7`.
It verified the committed resize and late owner departure, zero native app
starts, one destination-change result, and both native task identities.
This run preceded the consistency UI edits.

The consistency pass shares the Layout and Apps mode controls, binds named
pickers to one pane, aligns monitor angle controls, and keeps saved launch
preferences in App settings. Scrolling retains the named app as its owner.
Initial phone UI passed. The first monitor harness sent CANCEL while DOWN was
still pending. Separate Child cases already cover that outcome. The monitor
harness now observes the admitted native pointer release before requesting
CANCEL and verifies the exact remaining pointer. Two subsequent starts reached
a Shizuku test-driver binding failure. Reopening the Shizuku manager restored
the binding without a code or fixture change.

The preceding Monitor run `20261209T134743.219094Z` passed 3,234 assertions on the
Black Shark, including one CANCEL for the single remaining pointer ID. The
rendered Rotate and Scrolling menus and expanded orientation status were
inspected at 320 DPI. In Split attempt `20261209T135021.080915Z`, the test's
navigation assertion looked for a view tag the phone app picker did not use.
The retained capture showed the named picker and its search restored after Up.
The test now observes the actual visible search field on the UI thread. The
same capture showed the bound picker uppercasing app rows, so the button style
now preserves the app and orientation label's original case.

The updated Android 11 Split run `20261209T135956.576123Z` passed 3,185
assertions. It checked the four monitor rotations, the named picker and restored
phone search, the stale Scrolling editor, and the late native launch guard.
The phone UI run `20261209T140547.098125Z` passed 559 assertions with the same
app and companion APKs. Rendered phone Single and Split Layout, the bound
pickers, Rotate, Scrolling and expanded status were inspected. The external
Layout scrolls within its menu surface. The phone keeps its full-height menu.
The inspected phone and monitor app rows retain matching title and subtitle case.

The same APK pair passed Monitor (`20261209T140635.853264Z`, 3,234 assertions)
and Child (`20261209T140914.020211Z`, 374 assertions). Monitor verified one native
CANCEL for the surviving nonzero pointer. Child verified the remaining app's
first tap and cancellation while UP was in flight. Split measured framework
touch injection to fixture dispatch at p50 62 ms and p95 96 ms over 100 samples
at 1920 × 1200 and 320 UI DPI. This measurement ends before rendering.

The latest host build passed formatting, lint, JVM tests, debug and test
assembly, and release Kotlin compilation. The tooling run with the visual
dependency passed 211 cases and skipped one Windows symlink case. Requirements,
documentation and the privacy guard passed. The new private archive verifies all
4,932 members and binds the current APK pair, screenshots and earlier scoped
results. The [verification summary](../../testresults/0.21.0/verification/summary.md)
records the APK pair used for each retained result. Physical-device coverage for
this UI pass is limited to the Black Shark. The guide's separate large-text
test does not cover every Layout, Apps, Rotate, and Scrolling combination.

Fresh architecture reviewer `/root/release_021_consistency_arch` returned
changes needed for pre-attestation tree `85cbee554022437dea90dcc2a17a3b1d1748c94f`
and digest `0ea3b7b8caa5462f73132967554e36ced1016bad5cae8b425e8c3ae753a5e4c2`
at `2026-12-09T14:15:53.059Z`. Switching from pane A to B disabled the old
Scrolling editor, but returning to A could enable it without reopening.
The editor now also captures the existing Split selection generation. The
round-trip test asserts that the old editor and direct stale writes stay blocked,
and reopening permits mode and speed edits only for the current app.

The final APK pair passed all 3,189 Split assertions on the same physical
Android 11 setup in `20261209T141839.335375Z`. Reopening persisted one mode and
one speed change to the selected profile and left its neighbor untouched.
The same 100-sample diagnostic now measured p50 61 ms and p95 77 ms to native
fixture dispatch, excluding rendering. Host quality and release Kotlin compilation
passed again. The phone UI, Monitor and Child results above retain the preceding
APK identity. The final code change affects only Split Scrolling editor ownership.

## Architecture approval before the hidden-pane follow-up

Fresh read-only architecture expert `/root/release_021_scroll_arch` approved
DexDroid v0.21.0, version code 54, at `2026-12-09T14:29:25.732Z` with no blocking
findings. The published baseline was v0.20.0 at
`e3abae6d5e38f483dc86ea34c82aac17f2e1c73f`. The expert verified the staged index
and pre-attestation Git tree `6120139fb341141f1fbc4f3d4b4d5603cf019aea` against
canonical digest `1cecd995ebfb99fea178d8a5bce2685139ab19b0c53fc285e74426f49dca8304`.

The cumulative review inspected the source, spec, system and feature diagrams,
common Layout and Apps behavior, pane-bound navigation, native display and app
ownership, resize and rollback, orientation and workspace migration, and Stop.
It checked the bounded Split input queue, Android 11 admission and revocation,
the exact terminal CANCEL pointer set, and the private and public delivery
boundaries. The shared Scrolling editor now requires the captured owner and the
original selection generation for both input and writes. The reviewer compared
the archived Mermaid source with the staged feature diagram and its rendering.

The reviewer verified the private ZIP and all 5,041 members, plus both local APK
hashes against the final device run. The final physical Split run passed 3,189
assertions, including stale mode and speed rejection, reopened editing for the
selected app, and the late launch guard. Host quality and release Kotlin
compilation passed. The review confirmed the distinct earlier APK scopes in the
[verification record](../../testresults/0.21.0/verification/summary.md). The
100-sample Split diagnostic ends at native fixture dispatch.

A full hardware sweep on the final APKs, other OEM/API behavior, Android 16
delayed Stop, custom titles and queue saturation, and broader latency and
accessibility coverage remain unverified. Hosted production packaging, release
report and archive validation, and both fresh final reviews remain required.

## Hidden-pane reveal ownership follow-up

Final reviewers `/root/release_021_final_orion` and `/root/release_021_final_vega`
rejected candidate tree `4b0c519899c84ae6d7b3e676577cce2f1fc63cd6` and digest
`1efbce8ae98b8ea0753fdb0539c25fca64772989c1406007de499bb3a3ee0f99`.
Their independent reviews found that a hidden pane's fullscreen reveal could
finish after its old app departed, then restart launch under the replacement
generation. Scoped architecture reviewer `/root/hidden_pane_launch_arch`
approved retaining the original generation from the start of the reveal through
orientation preparation and native dispatch.

The live request now reports a destination change once if its owner retired
during the reveal. Successful reveal geometry can stay in fullscreen with the
actual occupant. Orientation reconciliation handles a departed app's geometry.
An obsolete workspace or canceled restore retains its existing discard path, and
a failed reveal uses the existing resize rollback. Acceptance holds the reveal
completion until main receives both departure and same-package return. It checks
the single rejection, zero native app starts, both native task identities and
the neighboring orientation after restoring both panes.

The final Black Shark Android 11 Split run `20261209T144014.649151Z` passed
3,203 assertions. It observed one destination-change result with usable revealed
fullscreen geometry, zero native launch calls, and both original tasks after
restore. It also passed the Scrolling round trip and post-fence owner cases.
The 100-sample native dispatch diagnostic measured p50 62 ms and p95 79 ms with
rendering excluded. Host quality and release Kotlin compilation passed. The
[hardware verification record](../../testresults/0.21.0/verification/summary.md)
keeps the preceding phone UI, Monitor, Child and native Chrome Stop results on
their original APKs and links the renewed private archive.

## Architecture approval before hosted toolchain validation

Fresh read-only reviewer `/root/release_021_hidden_reveal_arch` approved DexDroid
v0.21.0, version code 54, at `2026-12-09T14:50:26Z` with no blocking findings.
The published baseline was v0.20.0 at `e3abae6d5e38f483dc86ea34c82aac17f2e1c73f`.
The expert verified frozen pre-attestation tree
`e22e35955a326cc2ebce9755d0f7abbab57ca4c1` and reproduced canonical digest
`d12bbaaea118b930b4a82a1ec75a2af80fd7d9c0080f6269b663dd4dbc92bd73` with the
candidate privacy check.

The cumulative review covered the system, component and feature diagrams,
shared Layout and app routing, Scrolling ownership, native Split geometry and
rollback, Android 11 contact admission and cancellation, Stop, workspace v1/v2,
and privacy and delivery. The expert traced the same app-owner generation from
before the hidden-pane reveal through orientation commit to native dispatch.
Departure rejects once without starting an app and reconciles the pane's
orientation. Obsolete sessions discard the work. A failed reveal uses the
existing rollback. The expert compared the archived Mermaid to staged source and
inspected the rendered sequence.

The expert verified all 5,147 private archive members, both final APK identities,
and the physical Black Shark Android 11 Split pass of 3,203 assertions in
`20261209T144014.649151Z`. Host quality and release Kotlin compilation passed.
Earlier UI, Monitor, Child and native Chrome Stop results retain their published
verification scope and APK identities. The 100-sample dispatch measurement ends
at the native fixture before rendering.

The full final-pair hardware sweep, wider OEM/API coverage, Android 16 delayed
Stop, custom window titles, queue saturation and broader latency and accessibility
remain unverified. Hosted signed packaging, report and archive binding, and two
fresh final approvals remain required. [Hardware verification](../../testresults/0.21.0/verification/summary.md)

## Hosted Gradle patch follow-up

The first reviewed branch commit `4ef9f1f0f93b9125c9002e454808c13d7544a494`
passed the local checks on Gradle 8.14.7. The protected PR's online Android lint
rejected that version after Gradle published 8.14.8. The two final approvals for
the earlier commit remain in its Git history. The failure and host evidence
are recorded by [the first PR host run](https://github.com/PhiLong-Ho/DexDroid/actions/runs/48330130063).

Scoped architecture reviewer `/root/gradle_patch_delivery_preflight` approved
updating only the distribution URL and SHA-256. The existing wrapper JAR
matches the checksum Gradle publishes for both patch releases. The Android
plugin, Kotlin version and lint policy remain pinned. This changes the host
build tool and requires fresh release review. [Gradle checksum reference](https://gradle.org/release-checksums/#8.14.8)

Gradle 8.14.8 passed a fresh local `qualityCheck`, debug and test APK assembly,
and release Kotlin compilation. The regenerated default-signed debug app and
companion APK hashes matched the original pre-resigning hashes exactly. All 50
app and 14 companion entries excluding signature files also matched the
signed Android 11 test pair. The earlier physical runs retain their original
APK identities. The [wrapper host archive](../../testresults/0.21.0/verification/gradle/archive.json)
contains the build log, structured tooling and JVM tests, and the APK comparison.

## Final release architecture approval

Fresh read-only architecture reviewer `/root/release_021_gradle_arch` approved
DexDroid v0.21.0, version code 54, at `2026-12-09T15:10:35Z`. No architecture
blockers were identified. The published baseline was v0.20.0 at
`e3abae6d5e38f483dc86ea34c82aac17f2e1c73f`. The reviewer reproduced exact
pre-attestation tree `df6af60b3ee48176196c2b451afeae30784b978f` and canonical
digest `22e050e7fe823225c8a778c877bed162a2a23b70fb5eb32b496104204da9db4f` and
confirmed the staged index matched.

The cumulative review covered shared Layout and Apps, pane visibility,
ownership, geometry and rollback, Scrolling and pointer state, Android 11 input
readback, admission and cancellation, Stop and workspace v1/v2. The reviewer
matched all four archived Split diagram blocks to the frozen source and
inspected the rendered hidden-pane sequence. The wrapper follow-up preserves the
Android source, dependencies, manifest, lint and workflows from `4ef9f1f0`.
The new distribution checksum and existing wrapper JAR match Gradle's published
checksums.

The reviewer verified both private archives. The fresh Gradle 8.14.8 host build
passed quality, debug and companion assembly, release Kotlin compilation and
all 325 JVM tests. The tooling run records one Windows symlink skip. Both APKs
matched the original build before device-test signing, and all 50 app and 14
companion entries excluding signatures matched the tested pair. Reused Android
11 evidence keeps its original APK and suite scope.

The full final-pair sweep, other OEMs and Android versions, Android 16 delayed
Stop, custom titles, queue saturation and broader latency and accessibility
remain unverified. The two fresh final approvals, protected PR host check,
hosted production signing and report/archive binding remain required.
