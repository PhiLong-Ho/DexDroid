# Two managed panes and transactional layout

[Code map and atlas](../README.md) | [Owning contract](../../specs/split-view.md)

## Scope and source

One physical host contains two TextureViews and one monitor shell. SplitWorkspace owns the second helper/display, staged layout and pane input. SplitLayout is pure geometry; confirmed enabled/direction/ratio/order are durable, native IDs and picker/contact state are transient. Layout and global Apps share [LayoutModeControls](../../../app/src/main/kotlin/dev/dexdroid/LayoutModeControls.kt). Only global Apps owns a selection that can resume its mode transition. Layout targets and empty panes open a picker bound to one logical pane.

The [reserved taskbar](monitor-taskbar.md) reduces native content height when
edges are Off. Both panes, divider, empty backgrounds and local app input use
`appWidth()/appHeight()`. Physical inverse rotation/Fit still uses full output;
contacts outside content cancel before pane injection. Center Apps visibility is
one preference shared by both empty panes, independent of their backgrounds.

Source entry points: [SplitWorkspace.kt](../../../app/src/main/kotlin/dev/dexdroid/SplitWorkspace.kt); [SplitLayout.kt](../../../app/src/main/kotlin/dev/dexdroid/SplitLayout.kt); [SplitLayoutPreferences.kt](../../../app/src/main/kotlin/dev/dexdroid/SplitLayoutPreferences.kt); [LayoutPanel.kt](../../../app/src/main/kotlin/dev/dexdroid/LayoutPanel.kt); [LauncherControls.kt](../../../app/src/main/kotlin/dev/dexdroid/LauncherControls.kt); [SecondaryDeskService.kt](../../../app/src/main/kotlin/dev/dexdroid/SecondaryDeskService.kt); [SessionService.kt](../../../app/src/main/kotlin/dev/dexdroid/SessionService.kt). Read current symbols and requirement checks
before changing behavior; this page is a high-level map, not an exhaustive call graph.

## Component overview

```mermaid
flowchart TB
    Shared[LayoutPanel and LauncherControls] --> S[SessionService]
    S --> W[SplitWorkspace]
    W --> Geometry[SplitLayout, PaneGeometry and full-output transform]
    Menus[Phone and monitor] --> Shared
    Menus --> Profile[Named AppProfilePanel]
    Profile --> S
    S --> Store[AppPreferences]
    W --> Prefs[SplitLayoutPreferences]
    W --> Primary[Primary DeskService display]
    W --> Secondary[SecondaryDeskService display]
    Geometry --> Host[Two textures in one rotated physical host]
    W --> Input[Bounded pane input and contact owners]
```

## Representative sequence

```mermaid
sequenceDiagram
    participant UI as Shared mode or layout action
    participant S as SessionService
    participant W as SplitWorkspace
    participant H as Host staged layout
    participant D as Two shell display owners
    UI->>S: Direction, Single, ratio, swap or fullscreen
    S->>W: Configure captured workspace
    W->>W: Invalidate pickers and fence pane input
    W->>H: Stage geometry and await measured native bounds
    H-->>W: Surface preparation completes
    W->>D: Worker resizes and attaches native surfaces
    alt Current transaction succeeds
        W->>W: Commit layout and saved preferences
        W-->>UI: Ready and resume only latest valid picker
    else Resize fails
        W->>D: Restore previous native layout
        alt Rollback succeeds
            W-->>UI: Report failure and rejected picker stays inert
        else Rollback fails
            W->>S: Stop current session and report recovery
        end
    end
    Note over S,W: Workspace and generation guards<br/>reject stale callbacks
```

## Independent app orientation

[PaneGeometry](../../../app/src/main/kotlin/dev/dexdroid/PaneGeometry.kt) supplies
the centered content rectangle and 180-degree transform for explicit choices.
SplitWorkspace keeps a committed choice by logical pane and package. The host
stages only that pane's changed producer size. Local input uses the same rectangle
and inverse transform after the outer rotation/Fit transform.

A confirmed departure invalidates its old orientation owner and advances that
pane's app ownership generation. A same-package child activity or unavailable
observation preserves the generation. Rotation and prelaunch resize capture it
before staging and check it at commit. A failed launch checks it again before
restoring old ownership. SplitWorkspace reconciles an outstanding reset after
Close, launch and display completion service their continuations. Keep also
unblocks reconciliation after a monitor preview.
The common preview entry checks for an active pane resize before setting
confirmation state.

```mermaid
sequenceDiagram
    participant UI as Rotate or Apps
    participant W as SplitWorkspace
    participant H as Pane texture
    participant P as Pane helper
    UI->>W: Submit logical pane and orientation
    W->>W: Capture app ownership generation and cancel affected input
    opt Launch destination is hidden in fullscreen
        W->>P: Reveal the destination through the workspace resize
        P-->>W: Reveal completes
        break The captured app owner retired during the reveal
            W-->>UI: Report destination changed without staging orientation or starting an app
        end
    end
    W->>W: Fill a matching slot or fit the oriented output aspect
    W->>H: Stage app bounds and wait for layout
    W->>P: Fence input and resize if dimensions changed
    alt Still owned and app generation unchanged
        P-->>W: Native resize complete
        W->>W: Commit geometry and resume scoped input
        opt One-time or saved orientation launch
            W->>W: Fence input and recheck the main-observed pane owner generation
            alt Prepared owner remains current
                W->>P: Submit launch and confirm the current task package
            else Prepared owner departed before dispatch
                W->>P: Restore Follow pane without issuing a launch
                W-->>UI: Report destination changed once
            end
        end
    else Rejected or failed
        W->>P: Restore confirmed geometry if still owned
        W-->>UI: Report failure or stop if recovery fails
    end
    opt Task departed during Close, launch, or display work
        P-->>W: Confirm departure and advance the pane app generation
        W->>W: Finish current work and its continuations
        W->>P: Restore Follow pane with a scoped resize
    end
    Note over W,P: Other pane keeps display, task and geometry
```

## Change and verification boundaries

Native navigation stays within the selected app's Android task history. The
[legacy readiness helper](../../../app/src/main/kotlin/dev/dexdroid/LegacyInputWindow.kt)
focuses the existing owned task without Recents activation and validates its
display, top task, component and UID before accepting readiness. App root exit
does not release either pane display or restore the phone controller over an app
the user intentionally opened there.

```mermaid
sequenceDiagram
    participant Host as Phone or physical monitor input
    participant W as SessionService and SplitWorkspace
    participant D as Captured pane shell helper
    participant A as Android app task history
    Host->>W: Native Up contact or targeted Back key
    W->>D: Route to captured pane and owned display
    opt Android 11 readiness changes
        D->>A: Focus existing task without Recents
        D->>D: Revalidate task, display, component and UID
    end
    alt Legacy target stale or input window unavailable
        D-->>W: Drop complete contact or key and report pending
    else Current target ready
        D->>A: Inject native input
        A->>A: Navigate child, return to parent or finish root
        A-->>W: Observer reports current task or empty pane
        alt Underlying task remains
            W-->>Host: Keep its app visible and controllable
        else Pane empty
            W-->>Host: Show pane-local Apps launcher
        end
    end
    Note over Host,A: Other pane, display identities and phone foreground choice remain intact
```

Callbacks and picker continuations validate workspace, generation and operation serial. Actual surface waits, Android 11 compositor-detachment fencing and fresh secondary binding tags are detailed in ARCHITECTURE.md. Contact/key target ownership survives selection changes. Earlier Android 11/16 consolidated full-suite runs are historical context; the current navigation candidate's outcomes and gaps are in the [change record](../../changes/legacy-navigation-focus.md). Forced privileged root migration remains a separate unresolved Samsung diagnostic; physical hardware latency and during-Fit static appearance remain gaps. These sequences are not a compatibility guarantee.

See [requirements and explicit gaps](../../requirements.json). Diagram arrows
describe current responsibilities/intended paths, not successful runtime verification.

Modern initial-DOWN rejection uses the same per-pane DeskService ownership. The
[input sequence](input-and-navigation.md) details stable target/window diagnosis,
checked verifier cancellation, complete-stream suppression and fresh retries.
Unknown failures retain explicit teardown rather than claiming safe recovery.

The migration's failed Android11 held-key case uses the bounded debug-only
[diagnostic sequence](input-and-navigation.md#debug-only-held-key-diagnosis).
SplitWorkspace captures mutable key/pane state on its app owner before enqueue;
worker records use that immutable tuple. The original64event queue and accepted
cancellation drain remain intact. DeskService records its actual suppression or
injection decision without retries/focus changes, and the separate fixture reports
its own delivery callbacks. The original deadline failure is retained through
late-release cleanup; this instrumentation does not establish a product fix.
