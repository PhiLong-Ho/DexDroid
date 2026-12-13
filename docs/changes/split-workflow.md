# Split workflow review

The user asked to rotate either split app in place, use the existing launch
orientation shortcut and app settings in split, restore a saved workspace from
DexDroid, and replace the large circular pointer with a resizable black arrow
with a white outline. The user also asked for App settings to configure an app
that has not been opened, so changing preferences does not require pane focus.

## Current workflow audit

| Task | Current behavior | Proposed behavior |
| --- | --- | --- |
| Rotate one open app | Rotate changes the entire output. Split has no app target in this menu. | Keep monitor orientation and add a row for each visible occupied pane in split. |
| Launch once with a different orientation | Long press works in Single. Both launchers suppress it in split. | Hold the app's spatial launch button. Show the app, destination and current choice before launching. |
| Configure a specific app | Save in split stores scroll values for the active app. A menu can label the old app after focus changes. An app must run to be configured. | Select an installed app in App settings and edit its saved preferences before launch. Keep the named app as the target when focus changes. |
| Restore an arrangement | Requires a pinned Home shortcut even when the saved workspace is shown in Settings. | Restore from the saved workspace section on either surface. Keep pinning available. |
| Point precisely | The custom pointer paints a 26 px circle around the hit point. | Draw an arrow from its tip and add a shared size setting with preview. |

## UI preflight

`/root/split_ui` audited the current source for the phone and monitor. No current
render was reviewed. Keep the controller and touchpad footprint. Put the existing
monitor rotation control and the app targets together in split Rotate, so either
pane can be reached without clicking inside its app. Use the current spatial
labels after Swap. Show empty and unavailable panes plainly. Preserve the Apps
search and scroll position on Up from a one-time orientation chooser. Holding a
destination must not launch, resize or reveal a hidden pane before the choice.

```text
Rotate                         ×
  Monitor orientation           ›
  Left · Reader                  ›
  Right · Browser                ›

Settings / Workspace shortcut  ×
  Current workspace · Save or Update
  Saved workspace · apps and layout
  Restore workspace
  Add to phone Home screen
  Clear saved workspace

Settings / Input / Pointer size ×
  Arrow preview
  Small   Default   Large
```

The user explicitly asked for in-app Restore and the pointer appearance and size.
Those controls reuse their existing settings sections. The visible result when
app orientation differs from pane shape, cross-mode app preference semantics and
whether workspace restores capture one-time pane choices require decisions before
implementing the pane rotation path.

The recommended user experience is to fit portrait or landscape content upright
within the existing pane, with bars when needed and two explicit flipped
variants. Follow pane preserves the current fill behavior. The alternative is a
quarter-turn of the entire app frame, which fills the pane but turns text
sideways. The UI expert recommends one saved orientation per app across modes
and capturing each pane's current orientation when saving a workspace. The subsequent implementation request authorized these defaults.

### App settings follow-up

Add a searchable app picker to App settings on both surfaces. An installed app
must be configurable even with neither pane occupied. Opening a settings row
must not launch the app, select a pane or route input to it. The editor must show
the app being edited and preserve that target through focus and layout changes.
The UI and architecture experts agreed on a package-targeted editor backed by
the existing app catalog. Saved edits govern app defaults. The live Rotate
control and launch-only chooser apply temporary choices, which can be copied
into a saved profile explicitly. An active gesture must keep its resolved
scroll settings through release or receive a complete app-specific cancellation.
The experts differed on one shared orientation versus separate Single and Split
defaults because the current output rotation and proposed pane orientation use
different reference frames. The implementation must settle that conversion or
use separate defaults before writing any new orientation preference.

## Architecture preflight

`/root/split_arch` inspected existing ownership and proposed reusing
`WorkspaceShortcut.request()` from the shared panel without a new intent or
restore sequence. Pointer rendering can retain the existing full-output hotspot,
idle owner and visual layer, with a bounded preference in SessionService.

Per-pane rotation affects `SplitWorkspace`, native display sizing and staged
layout, texture transforms, inverse input, lifecycle cancellation, and saved app
and workspace values. `SessionService` currently sizes both native displays during
configuration. A pane-only change must preserve the other app and capture the
current pane, display, task and geometry through completion or rollback. The
choice of fit versus turned frame determines producer and hit geometry.

## Feature interaction review

The [Feature Interaction Review skill](../../.agents/skills/feature-interaction-review/SKILL.md)
was applied to the pending Split changes. The review traces the current source
and uses the UI and architecture preflight above. All expectations in this
table are proposals for the next implementation. Existing runtime evidence is
listed separately below.

| Interaction and source | Current behavior or gap | Expected behavior or open decision | Acceptance and evidence |
| --- | --- | --- | --- |
| Pane Rotate × Layout, monitor rotation and profiles. [SplitWorkspace](../../app/src/main/kotlin/dev/dexdroid/SplitWorkspace.kt), [SessionService](../../app/src/main/kotlin/dev/dexdroid/SessionService.kt) | Rotate changes the shared output and may remember it in the monitor profile. Split resize currently stages both producers. | Keep monitor and app orientation separate. Recommend upright content fitted within its pane, plus flipped variants and Follow pane. Keep the other app's task, display and geometry. Attach the override to the logical pane's app through Swap and fullscreen. Clear it on app replacement or End split. | Rotate a live app after Swap. Observe its new native bounds and pixels, preserve the other app's display and input, and verify monitor profile values. Exercise both split directions and fullscreen/restore. Pending. |
| One-time launch × destination and feedback. [LauncherControls](../../app/src/main/kotlin/dev/dexdroid/LauncherControls.kt), [SplitWorkspace](../../app/src/main/kotlin/dev/dexdroid/SplitWorkspace.kt) | Launch buttons resolve spatial positions at action time. Split accepts an orientation parameter but launches with workspace orientation. An app already in the other pane is selected. | Capture the intended pane when the chooser opens. Up or Close leaves geometry and apps alone. A legitimate launch into a hidden pane can reveal it after confirmation. Reject stale destinations after layout or session changes. Selecting an already open app must not reconfigure its pane as a side effect. | Hold after Swap, cancel from a hidden destination, then choose a valid orientation. Exercise a stale chooser and an app already open in the other pane. Check final app, pane, render and launch status. Pending. |
| App settings × offline editing, focus and launch defaults. [AppCatalog](../../app/src/main/kotlin/dev/dexdroid/AppCatalog.kt), [SessionService](../../app/src/main/kotlin/dev/dexdroid/SessionService.kt) | Save and Reset use the active package. An existing menu can name a previously selected app. The single-view preference stores an output rotation value. | Pick an app from the catalog and save settings by package while the desktop is stopped or while another pane has focus. Recommend one semantic app default across modes, with explicit conversion of legacy values. Offer a deliberate way to copy a live orientation into the profile. Reset the named profile. | Edit A with the desktop stopped, then edit A again while B gains focus. Launch A in each mode and verify its default, B's values and the monitor profile. Verify a one-time override leaves the saved default intact. Pending. |
| Saved scroll settings × a held gesture. [MainActivity](../../app/src/main/kotlin/dev/dexdroid/MainActivity.kt), [SplitWorkspace](../../app/src/main/kotlin/dev/dexdroid/SplitWorkspace.kt) | The phone gesture and selected-pane wheel paths read the currently selected app's scroll settings. Editing through a second surface makes a mid-gesture change possible. | Apply new values to the next gesture for that package. Finish a held gesture with its captured settings or cancel that stream completely. Preserve the other app's input and native wheel axes. | Start a scroll on A, save new settings for A from the other surface, and complete the gesture. Verify the next gesture uses the new values and B keeps its own behavior. Pending. |
| Workspace × per-pane overrides and older saves. [WorkspaceSnapshot](../../app/src/main/kotlin/dev/dexdroid/WorkspaceSnapshot.kt), [WorkspaceShortcut](../../app/src/main/kotlin/dev/dexdroid/WorkspaceShortcut.kt), [restore sequence](../../app/src/main/kotlin/dev/dexdroid/WorkspaceRestore.kt) | Version 1 stores output rotation and app identities. Capture reconstructs launcher entries. Restore starts split launches with no pane orientation, and its synchronous restore guard ends before an asynchronous resize callback. | Recommend storing the committed pane choices in new records, including a one-time orientation. Older workspaces should explicitly follow their panes as before. Preserve the captured choice through launcher lookup, then apply it without editing app defaults. Keep restore ownership through async resize and stop on failed or canceled work. | Restore both panes after changing an app default. Restore a version 1 record with a newer app default and verify legacy layout behavior. Exercise an empty or hidden pane and cancel during prelaunch resize before another app is opened. Pending. |
| Pane geometry × touch, pointer, taskbar and Fit. [SplitWorkspace input](../../app/src/main/kotlin/dev/dexdroid/SplitWorkspace.kt), [DesktopViewport](../../app/src/main/kotlin/dev/dexdroid/DesktopViewport.kt), [monitor input map](../architecture/features/input-and-navigation.md) | Native touch, hover and wheel currently offset coordinates by the pane origin. A fitted or flipped pane adds a local transform and can contain bars. | Compose the output transform and one committed pane transform in both directions. Keep the arrow tip at the actual hit point. Reject input that starts in pane bars and cancel app contacts leaving the app region using their original target and transform. Keep the divider and taskbar in the existing shell input model. | Tap an asymmetric target with monitor touch and the phone pad under composed rotation and Fit. Drag out into a pane bar and verify cancellation. Check native mouse position and wheel and keep Apps/Controls reachable. Use pure mapping checks across all quarter turns. Pending. |
| Native keyboard × pane resize and failure. [Native keyboard flow](../architecture/features/native-monitor-keyboard.md), [SplitWorkspace](../../app/src/main/kotlin/dev/dexdroid/SplitWorkspace.kt) | Keyboard and held keys follow native display/application focus. A pane resize can change its buffers and app insets, including while another pane is editing. | Keep stable display identities and existing focus ownership. On failed resize, restore the last confirmed geometry before resuming input or use the existing session recovery path. A stale callback must never affect a replacement pane. | Type into B while rotating A. Verify the next key reaches the intended editor, then exercise one failed resize and one Stop during rotation. Verify native IME on a supported version and Android 11 legacy input separately. Pending. |

Prioritize the geometry/input and restore-ownership rows before shipping pane
rotation. Use the package-targeted App settings editor as the seam for the
offline configuration work. The user-facing decisions are the behavior of a
rotated app in an incompatible pane shape, whether Single and Split share the
saved default, and whether a workspace captures its current pane overrides.
The user authorized the recommended choices in the subsequent implementation request.

Use FR-031 through FR-033 for the split launcher, geometry and input scenarios,
FR-038 for workspace compatibility, and the owning app settings and native
keyboard contracts for their combined cases. Extend the existing split, input
and workspace suites after the behavior is settled. Their current results apply
to the independently implemented Restore and pointer work described below.

Architecture impact of this workflow update is limited to preflight guidance.
The shared skill is mirrored in the local template checkout. Both copies passed
skill validation and the updated workflow diagrams were rendered and inspected.

## Acceptance to run

- Restore a saved layout using the actual Settings control on phone and monitor
  without pinning. Verify the same validation, layout, app placement and feedback.
- Select and persist pointer sizes on both surfaces. Verify rendered shape,
  contrast, hotspot, idle/fade, touch takeover, rotation and Fit.
- For pane rotation, verify both directions, Swap, four output rotations, Fit,
  fullscreen/restore, app-local input and cancellation, unrelated pane ownership,
  stale launches and rollback, and the resolved save/reset/restore rules.
- Edit app settings before launch on both surfaces. Verify the saved values apply
  to the named app, survive a focus switch, and leave the other app's settings and
  running layout alone.

## Local implementation and verification

Restore workspace and Pointer size are implemented on both screens. Their host,
emulator, visual and archive results are in the [development verification record](../../testresults/0.20.0/split-workflow/summary.md).
Per-pane orientation, split launch holds and package-targeted App settings are
implemented for the phone and monitor. Their verification is tracked separately
from the earlier pointer and Restore work in the [pane orientation verification record](../../testresults/0.20.0/split-workflow/pane-orientation/summary.md).

## Implementation decision

The user authorized upright fit, a shared semantic launch default and workspace
capture of committed pane choices. Legacy integer preferences keep the existing
Single behavior. Version 1 workspace records explicitly use Follow pane. The
one-time chooser captures the logical destination and preserves the picker's
query and position on Up.

The fresh architecture expert `/root/split_fit_arch` approved the scoped pane
transaction, shared fitted rectangle and inverse input transform, and end-to-end
restore guards. SplitWorkspace keeps native display ownership. The affected pane
waits for TextureView layout and input fencing before its helper resizes. A
failure rolls back confirmed geometry. Failed rollback uses existing Stop
recovery. The other pane retains its producer and native task. One-time and live
choices are transient until saved to a profile or captured in a workspace.

## Single and Split consistency review

Focused UI expert `/root/single_split_consistency_ui` reviewed the complete
launch, Layout, Rotate, Scrolling and settings flows on both surfaces. The
proposal retains the existing action count and immediate mode switching. The
user chose App settings as the only place to save launch preferences on both
screens in review `R-1796822135-0-51505247813632`.

The UI review compares the physical Black Shark menu captures in the Android 11
Split, UI and Monitor runs indexed by the
[release verification record](../../testresults/0.21.0/verification/summary.md).
The reviewed builds share the launcher, layout and rotation code. The most recent
touch-only repair changed input admission. The captured app content is a fixture.

| Priority | What happens today | Recommended change |
| --- | --- | --- |
| P1 | Layout's Open left or Open right and the monitor's empty-pane Apps button open the global Apps picker. Split mode and both destinations appear again. The second choice can override the original destination. | Reuse the same Apps list in both flows. The global entry exposes layout modes and actions for each available destination. An entry that already names a destination shows it in the heading and uses the entire app row to launch there. Preserve the two-action global path and the bound logical pane. |
| P1 | The Layout page uses an On/Off toggle and a separate Direction row. Apps uses direct Single, Left/right and Up/down choices. Layout says Fullscreen / restore and Close app without naming the app or its pane. | Use the same direct, checked mode selector in both places. Show split-only controls beneath it. Put the affected app and pane in the fullscreen, restore and close action text. Keep the existing rule for which app survives returning to Single. |
| P1 | Rotate opens the four monitor angles directly in Single and puts those angles behind another row in Split. Only the phone offers Save for app under Single monitor orientation. One-time and live choices also present their scope differently. | Keep the existing four monitor choices in the same place in both modes. Use a separate App orientation section for live pane actions. Show the bound app and whether the choice applies now, once, or by default. Prefer the existing named App settings editor on both screens so Save has one home. Preserve existing Single monitor behavior and separate Split pane rotation. |
| P1 | Scrolling can keep a title naming one app while its actions follow another active package. Status can show Default when a named semantic orientation exists and omits a live Split override. | Bind the scrolling editor to the named app when opened. If that owner disappears, disable the stale action and offer to reopen. Show the resolved live orientation and the saved launch choice with distinct labels when they differ. |

The phone keeps its existing control row and full touchpad footprint. Both
screens keep the shared monochrome controls, plain Up and Close icons and the
center Apps preference. The phone uses its system keyboard. The monitor keeps
its existing keyboard behavior and panel sized to the available display area.

```text
Global Apps                            Bound Apps
Open on monitor              ×         ‹ Open in right pane          ×
Single | Left/right | Up/down          Search installed apps
Search installed apps                   App name                whole row
App name          Left   Right          Hold row for one-time orientation
```

Up returns to Layout when it was the parent. Close and a monitor outside tap
dismiss the flow. An empty-pane shortcut opens the bound picker directly.
Search and scroll return from a one-time chooser. Swap, display changes and
pane replacement must either keep the same live logical destination visibly
identified or disable the old picker. A successful launch dismisses the flow.

Rendered acceptance will compare Single, left/right, up/down and a maximized
pane across the phone and monitor. Launch acceptance covers global and bound
pickers, empty and occupied destinations, both spatial directions, Swap,
keyboard activation, hold, search and Back. Status and rotation acceptance
checks the named action target, live versus saved state, and unaffected pane.
Representative portrait and landscape monitor frames include Fit, 240 and 320
DPI, normal scaling, and a larger font to check clipping. Private fixture
captures remain in the local evidence archive.

| Feature interaction | Agreed behavior and planned acceptance |
| --- | --- |
| Bound Apps × Swap/fullscreen/empty pane | An entry from Layout or an empty pane uses the same logical target through selection changes. Verify the spatial label updates for a still-valid target, or the action becomes disabled after reconfiguration. A confirmed launch can reveal its existing hidden target after resize. |
| Global Apps × Layout modes | Use one mode selector. Verify end-of-Split app retention after Swap, immediate direction changes, and a fresh usable picker after a refused change. |
| Rotate × named settings × profiles | Rotate changes current orientation. Saving/default reset uses App settings. Verify a semantic saved preference and a migrated legacy angle remain distinguishable from an independent live pane choice. |
| Scrolling × app focus × held contacts | Recheck the named target before committing a mode or speed change. Verify reopening after focus changes, a stale control does not edit the wrong app, and input for the neighbor retains its existing behavior. |

Architecture preflight `/root/single_split_ui_arch` approved reuse of the
existing native and preference paths. Layout owns no launcher selection.
Global Apps alone can resume its authorized mode change, while a bound picker
retains the exact logical selection across its one-time chooser and Back.
Use distinct orientation codes for Single output and Split app orientation.
Scrolling rechecks its original display, workspace, package, and app owner at
write time. The current physical Android 11 runs passed Split, phone UI,
Monitor and Child. The [rendered reference index](../ui-references/split-workflow.json)
binds the latest inspected phone Layout and bound picker, monitor rotations,
Rotate, Scrolling and status captures to the private archive. Android 11 OEMs
beyond the Black Shark and every font-size and density combination remain
unverified for the revised menus.

## Follow-up proposal for menus and Split scrolling

UI reviewer `/root/menu_simplification_ui` inspected the shared menu source and
archived synthetic phone and monitor captures. The Single **This launch only**
picker uses chevrons for final choices. The Split picker and saved-orientation
editor use radio rows. The named app profile groups two scrolling controls in
one long list without separate labels. Workspace shows repeated explanations
around the current and saved snapshots.

Architecture reviewer `/root/split_pointer_focus_arch` approved the approach of
resolving a phone touchpad scroll to the pane under the pointer when the gesture
starts. Full hover-to-focus would change fresh key and Back routing and which
app a selected-app editor controls. Android 11 may focus the native task during
input-window readiness. Physical keyboard and IME behavior needs device evidence.

| Interaction | Proposed behavior | Acceptance to verify if approved |
| --- | --- | --- |
| One-time rotation and saved defaults | Use shared checked radio styling for the four Single angles on phone and monitor. Show the launch-only scope once. Using the preselected ordinary launch angle still starts the app. | Check successful activation, stale target, Up preserving the search, and an unchanged saved preference. |
| Named app editor and quick scrolling | Give the named editor short Launch orientation and Phone scrolling summary rows. Label Mode and Speed separately inside Scrolling. Keep a single named draft and explicit Save. The active-app scrolling shortcut explains that changes save immediately. | Verify offline app editing, draft preservation on Up, a named reset, and active app changes invalidating only their live editor. |
| Workspace and settings actions | Keep concise Current and Saved summaries and one replacement warning next to Restore. Keep Save or Update and Restore prominent with operation status nearby. Keep optional actions below. | Compare saved, empty, and restoring states on both screens and retain the existing availability, Back, and recovery behavior. Changing empty-state visibility is a separate design decision. |
| Phone pad scrolling and keyboard selection | Route a fresh two-finger gesture to the occupied fitted app under the cursor. Capture that app's mode and speed through the gesture. Preserve click-to-select and the native mouse wheel path. Menus receive input before apps. | With A selected, scroll B once in each mode, keep DexDroid Back and typing on A, and verify legacy native focus separately. Check empty panes, Fit, divider, held contacts, app departure and Stop. |

The user approved the menu and scrolling follow-up and added the report that
Portrait leaves bars in a 50/50 pane that Follow pane fills. Architecture reviewer
`/root/portrait_pane_geometry_arch` approved applying the shape rule in
`PaneGeometry.fit`, retaining the same native producer, shared transform and
rollback path. Square or opposite-shaped slots continue to fit the configured
aspect. Profiles and workspace snapshots keep their existing stored values.

The named profile applies only edited fields on Save so changes from another
surface can survive. Phone Swipe and Wheel capture the fitted pane and its app
preferences at recognition. A layout or app-owner change revokes the
held route. Swipe reuses the phone contact cancellation path and keeps the
existing selected pane. Workspace keeps disabled action availability and places
brief operation feedback and the replacement notice alongside the main actions.

The [follow-up verification](../../testresults/0.21.0-split-sizing/summary.md)
records the actual Android 16 pane dimensions, native edge touch, menu checks,
Android 11 emulator scopes and retained failures. The
[visual reference index](../ui-references/split-workflow.json) identifies the
inspected synthetic physical monitor captures.

## Android 16 launcher hold crash

Three Xiaomi 14 crash entries end in Android's `ViewRootImpl.performHapticFeedback`
after a native long click. The phone opens the one-time orientation chooser by
dismissing the source dialog inside the long-click callback. The active app's
Rotate menu uses a separate geometry transaction.

Architecture preflight `/root/launcher_hold_arch` approved deferring the picker
transition until the native event returns, then validating the captured picker,
row and pane. The same lifecycle applies to Single launcher holds on both
surfaces. The visible controls, feedback settings and orientation geometry keep
their existing contract, so this recovery requires no UI design decision.

| Interaction | Expected behavior | Acceptance |
| --- | --- | --- |
| Native hold and picker replacement | Source stays attached through native feedback. Chooser opens for the app and pane held. | Check ordering and apply a one-time orientation. |
| Hold and picker dismissal or destination invalidation | A pending chooser with a retired owner stays closed. | Dismiss during the dispatch turn and verify no chooser or highlight returns. |
| Active app rotation and other pane | Only the named pane changes. | Exercise live Rotate and verify the neighboring app and display persist. |

[Crash and rotation verification](../../testresults/0.21.0-rotation-hold/summary.md)
records the native Xiaomi holds, both live pane rotations and the emulator
regressions with their private evidence.
