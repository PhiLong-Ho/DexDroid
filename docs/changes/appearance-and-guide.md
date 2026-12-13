# Appearance and concise help

Users can follow Android or choose Dark, Dim dark, or Light in the same
searchable Settings on the phone and monitor. New installations follow Android
with Light by day and Dim dark at night. The guide and instruction-heavy
help pages lead with actions, keep their headings and offline illustrations,
and leave platform-specific details at the relevant recovery page.

`/root/appearance_ui` reviewed the shared setting, the guide and the palette.
The review recommended immediate radio selection, existing navigation and
offline visuals, lighter secondary copy, and distinct focus cues. The user's
request to continue authorizes this design. Dim dark is an interpretation of
the Vimium reference.

`/root/appearance_arch` approved paint-only updates via the existing UI refresh.
Replacing windows would cancel input or menu state. The implementation binds
color changes to current views, including standalone touchpad help and split
empty-pane decorations. The recovery screen, app pixels and system-owned
keyboard keep their existing appearance.

| Interaction | Expected behavior | Acceptance |
| --- | --- | --- |
| Settings search and theme selection | One Appearance row shows the active choice. Selecting a checked option paints both controllers in place. | Open from search, change from each surface, then verify checked state and Back to the same query. |
| Connected monitor, Split and reconnect | One global preference, independent of layouts and monitor profiles. Existing views, apps, focus and display allocations survive the change. | Compare live display IDs and bounds around theme changes; verify a recreated surface reads the saved choice. |
| Help density and consequences | Diagrams supply the guide's gesture descriptions. Recovery and clear warnings remain available in context. | Confirm scope, safety details, typography, panel fit and offline visuals on both surfaces. |

## Public appearance

The user requested the themed animation stay exclusive to a separate private build.
UI reviewer mod_ui and architecture reviewer mod_arch approved retaining the
shared three fixed choices and two night choices. Remove private aliases on
both screens. Unknown fixed selections follow Android. Unknown night values
resolve to Dim dark. Read without rewriting preferences so switching builds
does not discard a choice. No media, player dependency or private UI in this tree.

The user chose a separate night picker in the dashboard. While following
Android, show a second radio group below the primary choices. It defaults
to Dim dark and remembers Dark across manual overrides.

`/root/system_theme_arch` approved handling Android UI mode in both activities,
resolving colors from application resources, and refreshing existing views
through SessionService. Recreating the monitor activity could detach the desktop.
The service handles configuration events while the phone is in the background.

| Interaction and source | Prior gap | Decision | Acceptance |
| --- | --- | --- | --- |
| [Stored choice](../../app/src/main/kotlin/dev/dexdroid/ControllerAppearance.kt) and upgrade | A palette and a user choice were identical. | Preserve explicit DARK, DIM and LIGHT. Resolve absent or invalid choices from Android. | Test legacy values, unavailable choices and same-color mode changes. |
| [Session](../../app/src/main/kotlin/dev/dexdroid/SessionService.kt) and night changes | Android can recreate a live monitor host. | Handle UI mode in place, including split decorations. Fixed choices ignore the change. | Check both surfaces, open panel, scroll, display ID and rotation. |
| [Search](../../app/src/main/kotlin/dev/dexdroid/SettingsSearch.kt) and settings | Search indexed only the three old colors. | Find automatic and fixed options with the same row. | Verify query retention and live summary. |
| Night choice and manual override | No independent night setting existed. | Daytime edits defer the colors until night. Fixed choices hide the night group. | Verify checked values, day/night switching and restoration on return. |

## Verification

On 2026-12-13 the local public development tree based on b18252f passed
`qualityCheck` with 330 JVM tests. The debug APK scan found no private theme
name in the compiled code or resources and no character or runtime assets.
The tooling suite passed 204 tests with eight skips. Coverage, requirements,
privacy and documentation checks passed. This change has no new device or
visual verification. Build outputs remain local until cleanup.

Historical [Follow system verification](../../testresults/0.21.0-system-theme/summary.md)
covers live night changes, the night selector, and both signed installations.

See the [scoped verification record](../../testresults/0.21.0-appearance/summary.md)
and the [appearance reference index](../ui-references/appearance.json) for private
emulator evidence and visual inspection. The [Xiaomi 14 follow-up](../../testresults/0.21.0-appearance-physical/summary.md)
covers native touch, persistence, monitor rotations and the phone focus retry.
