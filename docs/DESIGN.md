# DexDroid design contract

Phone and monitor use one monochrome language. The service provides the same
state and actions; the monitor omits the phone touchpad. Use `ControllerStyle`
for shared components rather than copying color/spacing constants per menu.
This document describes current tokens, not a new visual redesign.

Settings → General → Appearance shows the current theme and opens a vertical
radio list on both screens. Follow system is first and the Settings row pairs
it with the active palette. Only Follow system adds a second group below the
fixed choices, headed “When system is dark”, with Dim dark and Dark.
Each visible radio group has one checked value. Existing manual choices persist. Dark uses the
original near-black palette. Dim dark
uses a charcoal canvas (`#1C1D21`) and softer text (`#E1E2E5`). Light uses a pale
canvas (`#EDF0F2`), white panels and dark ink (`#24272B`).
Use the native checked shape alongside the color. Checked choices and
focus remain identifiable in every palette. The selection repaints current
views in place and persists across sessions. Managed app pixels, Android
keyboards, the phone-screen-off safety screen and black Fit bars retain their
own appearance.

Settings General → Device capabilities sits beside Diagnostic log on both screens.
Use a shared scroll body, fixed plain Up/title/Close header, Refresh/Diagnostic log
actions and six passive sections. Text verdicts distinguish prerequisites from
specific confirmations; no clickable-card styling or blanket compatibility badge.
Show read progress/failure and checked time separately, preserve focus/scroll,
and retain only current-owner readings. Copy/Share stays in Diagnostic log and
includes this sanitized report. It adds no main-row controls or touchpad footprint.
Passive report text reserves an 8dp end inset so native scrollbars do not cover
glyphs; action targets keep their existing width and alignment.

Settings → Workspace shortcut sits beside App settings on both surfaces. Its
shared scroll body has current summary, Save/Update, saved summary, Restore
workspace, Add to phone Home screen, Clear and live operation feedback. The
Restore row explains the replacement beside the action.
Actions are stacked; values wrap and update without rebuilding the page or
resetting scroll/focus. Save is disabled for empty/unstable/unknown occupancy and
transitions. Pin requires a saved snapshot and reports requested versus confirmed
honestly. Main controls and touchpad retain their space. One explicit shortcut
tap authorizes replacing the current arrangement; no repeated confirmation is added.
The phone launcher may add the icon immediately or ask for confirmation. Pin feedback
points to Home pages and manual app shortcut permissions if no icon appears. Both
launcher labels read "Restore workspace"; optional OEM paths belong in User guide.
Before changing the interaction, use the [UI preflight](WORKFLOW.md#before-implementation)
and [UI review skill](../.agents/skills/dexdroid-ui-review/SKILL.md). Present the expert's
concrete task/layout proposal before implementation and wait for material user
decisions. Exact authorized corrections may proceed after a brief review. A
proposal is not rendered acceptance, a golden approval or performance evidence.

When a requested design leaves placement, grouping or action accessibility
ambiguous, clarify with the user before choosing the dependent layout unless the
user explicitly delegates that choice. Preserve useful actions when removing a
shortcut; confirm their new home if it is unclear. Group a help icon with the
label it explains and balance opposing header actions around the centered group.

Color literals in the table describe Dark. Other choices use their own palette
for the same roles, including foreground icons and secondary text.

| Token/component | Current contract |
| --- | --- |
| App canvas | Near-black `#080808`; native monitor content may belong to another app |
| Panel/card | `#121212`, white foreground; ForceDark disabled for shell panels |
| Panel border/radius | `#2D2D2D`, 1 dp stroke, 22 dp radius |
| Option row | `#282828` border, 8 dp radius, at least 62 dp height |
| Panel padding | 18 dp horizontal; 12 dp top, 18 dp bottom |
| Row spacing/padding | 3 dp vertical margins; 12 dp horizontal, 10 dp vertical padding |
| Menu title | 22 sp; phone fixed 54 dp header |
| Row title/subtitle | 14 sp white; 12 sp `#9B9B9B` subtitle |
| App row | At least 72 dp; 36 dp app icon, 12 dp text gap |
| Search | At least 50 dp; single line; rounded row surface |
| Menu header icons | Plain 24 dp foreground vector, transparent resting fill, no circle/border; bounded ripple/focus, meaningful content description and independent 48 dp target |
| Selection | Real checked state, white checked/gray unchecked; never color alone |
| Display & Audio | Levels opens two labelled sliders with 48dp targets and Reset or Mute, then output selection. Level edits retain the page. |
| Main controls | One equal row: Apps/Rotate/Layout/Levels; desktop action in status, App settings in Settings |
| Optional phone-screen control | Plain 48 dp title-row icon immediately before Settings on phone and monitor Controls; reveal via Settings → Display, default Off; always retain monitor restore while off/pending/uncertain |
| Status | One shared status card; monitor state slightly emphasized, current settings readable |

## Menu readability and offline illustrations

The custom touchpad pointer fades over 200 ms after five idle seconds. Accepted
pointer activity restores full opacity synchronously without consuming the first
tap. Raw stationary pad contacts and relayed/controller holds protect visibility
until final release/cancel; intermediate finger lifts do not end the raw hold.
Monitor touch hides it immediately. Keys, status/video redraws do not reveal it
or extend inactivity. Android's native hardware cursor is platform-owned.
The custom arrow uses black fill, a white outline and a tip aligned to the hit
point. It follows the viewed desktop's orientation. Settings → Input → Pointer
size shows a preview and the shared Small, Default and Large choices. Size changes
apply immediately and preserve the existing idle and input behavior.

Settings has a fixed version/search area between the header and scrollable rows.
Search uses the same monochrome field on both surfaces, with an independent 48 dp
Clear icon when nonempty and polite result/no-match text. Titles, sections and
curated child terms filter existing rows without ranking or direct nested actions.
Keep values, disabled reasons and conditional Retry grouped with their control.
Empty queries restore the existing list and order; hide headings with no results.
Do not open a keyboard on entry/return. Phone uses native IME; monitor uses existing
rotated local keys, leaving at least one useful result and header controls reachable.
Back hides keys first; Up returns directly. Queries/scroll survive child navigation
within that surface's journey, reset on Close/outside/fresh entry and are never
persisted, logged or synchronized. Material design settled in
[Settings search](changes/settings-search.md); reference captures remain private.

Current private capture locations/hashes and review limits are indexed in
[menu readability references](ui-references/menu-readability.json). Keep this
index current when changing the pictured controls; raw device images stay private.
The [appearance references](ui-references/appearance.json) cover the theme
selector and concise help on the phone and in all four monitor rotations.
The [historical selector references](ui-references/system-theme.json) show
an earlier selector. The public build has three fixed palettes and two night choices.
See the [pane orientation references](ui-references/split-orientation.json) for
split app settings, rotation and workspace captures.
See the [split workflow references](ui-references/split-workflow.json) for the
workspace Restore and Pointer size controls.

Use a meaningful 24 dp monochrome vector before a Settings/action row's label,
with a 12 dp gap. Icons supplement text and live values; they are decorative
within the existing row, not extra actions or accessibility focus stops. Keep
trailing switches/selection/navigation separate from the wrapping weighted text
column. Do not use emoji, a font symbol in place of an icon, or a repeated generic
symbol where it would misidentify an action. App-provided icons remain exempt.

Passive guidance uses 16 sp semibold topic/subsection headings and 14 sp body
text with modest line spacing. Separate paragraphs by at least 8 dp and topics
or subsections by 12–16 dp. Ordered actions use numbered steps; independent facts
use bullets. Keep current state, instructions, consequences, operation feedback
and recovery visually distinct. Important warnings remain visible before their
existing consequential actions. Labels and text wrap and grow; never shrink
text or clip it to preserve a fixed card height.

User guide remains one continuous offline page in its current topic order.
Keep topics short and lead with actions. Labeled diagrams supply the gesture
reference. Keep detailed recovery in the relevant feature pages and show
warnings before consequential actions.
The phone Touchpad Info dialog reuses the five passive gesture sketches and short
native labels, followed by separated Scroll/pointer-idle/Diagnostic log bullets.
Use the shared panel and plain Close header; keep the header fixed while the body
scrolls, preserve native Back/outside dismissal and return to the controller.
Do not add a monitor touchpad, new Settings journey or gesture behavior.
Add compact native/code-drawn explanations for touchpad gestures, monitor edge
navigation, output rotation and split panes, with equivalent adjacent text.
Draw contacts/arrows as shapes; do not rely on emoji or specialist font glyphs.
Diagrams fit the available column and retain readable labels at enlarged font
scales; an illustration is not a clickable preview or a new mode selector.

This pass retains existing menu groups/action order, panel bounds, fixed headers,
Up/Back/Close, setup-action placement, main controls and touchpad geometry. It
adds neither topic pages nor accordions, and introduces no monitor-only column
layout. More reading space may increase vertical scrolling; scroll/focus must
not reset during state refresh. Follow the UI expert preflight recorded in
[the change record](changes/menu-readability.md); proposal images are not actual
rendered acceptance or approved screenshot goldens.

Phone menus fill the app window, keep header/Close fixed and scroll overflow.
Apps resizes around Android IME without hiding results or Close. Monitor menus
float with outside dismissal; they rotate/scale with the desktop and fit within
its bounds. Header Back, Settings and Close are plain icons in the established positions.
Titles have 8 dp horizontal padding between icon targets, one line with end
ellipsis and their complete accessible text. Keep a fixed 54 dp header and
48 dp icon targets; do not reclaim touch space when removing the visual fill.
With edge navigation Off, the reserved bottom taskbar height is 4% of the full
output's shorter edge, rounded to pixels and independent of app DPI. Square action
targets equal bar height; white glyphs use half its height and the gap uses one
sixth, all rounded to pixels. Use themed chrome without labels/circles/separator;
keep bounded feedback, tooltips and accessible names. This user-selected fixed
ratio has no size override and is a taskbar-only exception to 48dp targets.
The two actions form one compact centered horizontal group within the strip. Native single/split
app content ends above the strip; the bar never covers app controls. Shell/cursor
and rotation/Fit retain full-output coordinates. Edge On restores full content.
Show center Apps button defaults On; hiding it affects single/split empty icons
only, preserving backgrounds and taskbar access. Match geometry and state, while
preserving these intentional surface differences.

Verify state changes immediately on both surfaces. All toggles show their current
value. Save/reset/one-time app rotation use the same profile rules. No text may
show encoding fragments, replacement glyphs, clipping or accidental emoji in
place of native icons. App-provided icons/content are outside our monochrome rule.

For every UI change inspect actual screenshots for both surfaces: default/empty,
selected and disabled states, long app names, populated/empty search, keyboard,
scroll bottom, portrait phone and four monitor orientations. Include Fit and DPI
variants where layout changes. Assert bounds, hit targets, selected state and
outside-tap behavior in instrumentation. Pixel comparisons add regression evidence;
they do not verify interactions or replace human visual review.

Animations must settle without lingering overlays, duplicate navigation or stolen
app touches. Document the intended duration/easing in a changed component rather
than changing it independently on each screen. Performance-sensitive changes need
timings under the controlled setup in [QUALITY.md](QUALITY.md).

Protected-screen guidance uses a compact monochrome notice with native Info/Close
icons on the otherwise blank monitor, plus an Info action in the phone status card.
It never automatically replaces an open menu. Help follows the shared Settings
panel/scroll/header pattern on both screens and is also available in Settings.
Dismissed notices remain hidden until protection clears and a new episode starts.

Split view adds Control panel > Layout on both surfaces with shared icon rows, current
values, a 25-75% slider and equal/one-third/two-thirds presets. Single view shows
one Open app target; split shows two spatial targets side by side or stacked,
labeled Open left/right or Open up/down, mapping actual positions after Swap.
Targets directly open their named pickers. Tapping a row in a bound picker opens
the app in that destination and holding opens the one-time chooser. A bound
picker keeps the same search/list as the global one and limits it to the chosen
target. Hide split-only settings while Single is active. The main Apps action
directly opens a combined launcher overlay with a
Single / Left-right / Up-down selector and one search/list. Each choice applies
immediately: split directions enable and reveal both panes (also from fullscreen),
and Single ends split. No second enable toggle is required. Repeating the current
visible layout does not resize it. Split rows have two
48 dp minimum spatial launch actions; single rows retain normal tap/hold behavior.
Layout uses the same checked mode selector. Layout names the selected app and
position in pane actions and names the apps affected by ending Split. Opening
the launcher or changing its mode does not resize the main controller
or touchpad. Advanced layout controls stay
in Layout. Picker Up and system Back return to Layout when opened there;
Close dismisses the whole flow, including nested pickers. Successful launch dismisses the menu.
Pane selection is shown in status/menu values without a permanent app outline.
Fullscreen destination feedback covers the resulting full output. Press/cancel
does not resize or change selection; launch reveals the hidden fullscreen pane
and opens its app after successful resize, in the same action.

Only a pressed launch action softly highlights its destination (white at low
opacity, thin gray border), below menu panels; release/cancel/replacement clears it.
Empty backgrounds redraw within current pane bounds through direction/ratio/swap
and fullscreen transitions, including mixed empty/occupied panes. Hide the decorative
caption if it would overlap/crowd the centered Apps icon or exceed available width.
Mode completion refreshes launcher rows and layout; verify actual contrasting text
pixels in addition to view strings and hit regions.
The gray divider is 2 logical dp, with a centered 12 dp minimum grab band.
Empty panes reuse IdleDesktop's gradient, sparse corner lines, title and centered
Apps icon with the same single-view styling. Menus remain workspace-level overlays and dismiss outside;
the reserved taskbar stays outside native app bounds. App pickers name their destination
pane. Rotate presents the same monitor output choices across modes. In Split it
also lists the current apps with their live pane orientation. Saved launch
preferences live in the named App settings editor. In expanded status, use the
launcher preference reader and show live and saved orientation separately.
Choose a one-time angle with the same radio row styling in Single and Split.
The named app editor summarizes Launch orientation and Phone scrolling, with
separate Mode and Speed controls and a Save action for the named draft.
Scrolling keeps the write target aligned with the displayed app. Disable edits
if the target changes and provide a way to reopen.
Protected-screen guidance is confined to a visible protected pane.

Phone touchpad header has a 48 dp Scroll action at the left, a centered group of
Touchpad followed immediately by its 48 dp Info action, and a 48 dp remote Back
action at the right. Center the complete label/help group between the balanced
edge actions, rather than centering the label alone. The header consumes its own contact
sequences independently from pad gestures. Save/Reset app and a Scroll shortcut live
in Settings > App settings on both surfaces; desktop Start/Stop lives in status with a
plain stateful foreground icon with no resting fill, circle or border; retain its
independent 48 dp target, bounded ripple and accessible action name. Keep Settings in the app header.

Menu navigation follows [Android navigation principles](https://developer.android.com/guide/navigation/principles):
leading Up/Back returns one visited valid menu; a separate trailing X closes the
whole modal flow. Root menus have X only. System/hardware Back first hides an open
keyboard, then returns one level; a root dismisses. Outside/Fit dismissal closes the
whole monitor flow without click-through. Preserve parent Settings scroll and Apps
query. Main shortcuts start a fresh root. Selecting Monitor orientation or Pointer
speed returns to the parent after applying the value. Multi-setting/action pages
(Scrolling, Layout, Settings and App settings) stay open for successive changes;
Up/Back returns when finished. Use the same rule on both screens and skip
invalidated picker destinations.

Status cards start collapsed: monitor state and desktop Start/Stop share the top
row. Remove the triple-dot app-options shortcut. The status body is the shared
expand/collapse target, at least 48 dp high, with keyboard/accessibility actions.
Start/Stop and exceptional buttons consume their own contacts. A secondary-text
"Show details" / "Hide details" cue sits directly beneath and leading-aligned with
the monitor summary, inside the existing header. It shares the status-body target;
there is no chevron, separate disclosure button or extra action row. Start/Stop is
the sole trailing icon. A normal collapsed card fits within 80 dp; long names and
enlarged text may grow. Keep readable contrast, focus feedback and accessible
expansion state. This exact text-cue proposal was approved after UI expert review.
Workspace restoration may prefix the collapsed cue with a short semantic notice
and " · "; active progress remains visible and the terminal notice lasts 10 seconds.
Expansion still reads "Hide details" and retains the full last shortcut result.
This uses the existing cue and target, without adding a control or action row.
Announce changed restore phases/results politely, not periodic status refreshes.
Ordinary app launches reuse this cue for pending app/destination and terminal
feedback without changing picker dismissal or initial navigation. Pending is tied
to real operation completion. Failure recovery remains readable in phone details.
The collapsed cue is one line with end ellipsis and complete accessible text, so
progress does not consume another row or reduce the collapsed touchpad area.
A noninteractive monitor notice sits16dp inside the existing workspace's top
center, up to400dp wide, two lines,14sp white with near-black fill/thin gray border.
It belongs below modal layers and is excluded from hit testing, focus and input
ownership. It rotates/Fits with the existing shell, disappears with its host and
never creates a persistent dock. Terminal monitor notices expire after ten seconds.
Saved shortcut entry paints a monochrome starting acknowledgment before binding,
with no forced flash/minimum delay and no new controls.
Expansion is a shared remembered preference. Details hide without blank space.
Keep/Revert, protection and Shizuku
recovery actions remain visible when needed. Shared offline User guide and
Shizuku setup pages use Settings typography/cards, fixed Up/Close and scrollable
content. External setup launches are explicit user actions on the phone.

Turn off Developer Mode is a separate shared Settings page beside Shizuku setup.
Keep ordinary Stop and the main row unchanged. Explain the three switches and
other ADB/Shizuku app interruption before an explicit Stop & turn off confirmation.
Cancel/Up/Close before confirmation do not mutate settings. Pending disables
confirmation and duplicate startup; results remain on the phone after monitor
teardown. Per-switch observations distinguish Off verified, Still on and Could
not verify, with last-attempt time and separate daemon status. Manual phone
Settings opens the phone's main Settings, never a hidden Developer options
shortcut or automatic permission grant. Keep manual switch checks generic and
Use the desktop again collapsed initially; its shared Settings-style disclosure
exposes Expanded/Collapsed state and hides detail without blank space. Named OEM
examples belong in the guide, not the default shutdown instructions.

Diagnostic log stays in Settings with the same plain Up/title/Close header on both
screens. Shared content order is current context, Copy log / Share log / Clear log
Settings rows, feedback, then selectable 14sp history. Actions precede long history;
no additional main-screen shortcut or collection toggle. Share explicitly says it
opens Android sharing on the phone. Current context is separate from old events.
Refresh only changed text and defer history replacement during selection; retain
scroll. Clear keeps context and explains that new events may appear.

Native app keyboard placement uses one shared current-value switch before Pointer
speed in Settings → Input. The14sp title and12sp gray status use existing Settings
rows; the switch retains a48dp target. Keep requested On/Off separate from policy
pending/configured/unavailable/not-confirmed results. Configured never means a
keyboard rendered or text reached an app. Retry appears only for a failed check.
No extra main-row control or touchpad shrink. The native keyboard keeps the user's
selected IME appearance; local Apps/profile-name keys keep their current design.
An app keyboard may remain visible but dimmed behind a modal menu. The menu owns
its entire contact stream; outside dismissal must not type into either app.
Closing does not summon the native keyboard automatically; retap the app field
to resume. Local search/name keyboard navigation remains independent.
New installs/upgrades without a stored choice default Off. The release retains
this implemented behavior under the user's instruction to release the tested
build; no expired question or expert recommendation is treated as a radio answer.
