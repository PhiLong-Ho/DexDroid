# Display configuration and per-app settings

[Code map and atlas](../README.md) | [Owning contract](../../specs/display-and-app-settings.md)

## Scope and source

SessionService owns selected output geometry and reversible display preview. The
shared AppProfilePanel keeps the editor pointed at a named package and persists
through AppPreferences. Geometry maps pixels and input. Physical signal modes,
rendering dimensions and UI DPI are distinct.

Source entry points: [SessionService.kt](../../../app/src/main/kotlin/dev/dexdroid/SessionService.kt); [AppProfilePanel.kt](../../../app/src/main/kotlin/dev/dexdroid/AppProfilePanel.kt); [AppPreferences.kt](../../../app/src/main/kotlin/dev/dexdroid/AppPreferences.kt); [SplitWorkspace.kt](../../../app/src/main/kotlin/dev/dexdroid/SplitWorkspace.kt); [Geometry.kt](../../../app/src/main/kotlin/dev/dexdroid/Geometry.kt); [DeskService.kt](../../../app/src/main/kotlin/dev/dexdroid/DeskService.kt). Read current symbols and requirement checks
before changing behavior; this page is a high-level map, not an exhaustive call graph.

## Component overview

```mermaid
flowchart LR
    UI[Shared display settings] --> Session[SessionService state]
    Editor[Shared AppProfilePanel] --> Session
    Session --> AppPrefs[Named package AppPreferences]
    Session --> Split[SplitWorkspace app owner]
    Session --> Prefs[Confirmed SharedPreferences]
    Session --> Geometry[Geometry and staged host bounds]
    Geometry --> Worker[Native resize on worker]
    Worker --> Preview[Keep or Revert preview]
    Preview --> Commit[Commit or restore previous configuration]
```

## App settings and phone scroll

An explicit workspace or one-time launch choice wins over a saved semantic
orientation. Without either choice, Split uses Follow pane. Single uses an
existing legacy rotation before its session default. Saving a semantic choice
or resetting the package clears the legacy value.

```mermaid
sequenceDiagram
    participant UI as AppProfilePanel
    participant Pad as Phone touchpad
    participant S as SessionService
    participant P as AppPreferences
    participant W as SplitWorkspace
    UI->>S: Save the editor's captured package
    S->>P: Update its named defaults
    Pad->>S: Begin scroll at cursor position
    S->>S: Hit test the monitor shell first
    alt Cursor on shell
        S->>S: Route gesture to the visible shell
    else Split app area
        S->>W: Find occupied pane with fitted content under cursor
        W-->>S: Capture package, display, geometry and owner generations or reject
        opt Valid target
            S->>P: Read captured package scroll mode and speed
            alt Same owner, selection, session and geometry
                Pad->>S: Relay using captured profile and anchor
                S->>W: Deliver Swipe or Wheel without selecting the pane
            else Target invalidated
                S->>S: Cancel contact and require a fresh gesture
            end
        end
    else Single
        S->>P: Read active package defaults
    end
```

## Representative sequence

```mermaid
sequenceDiagram
    participant UI as Settings
    participant S as SessionService
    participant H as Host layout
    participant D as Shell display
    UI->>S: Preview resolution and UI DPI
    S->>S: Cancel input and stage geometry
    S->>H: Request measured native bounds
    H-->>S: Pre-draw preparation completes
    S->>D: Worker resize and Surface attachment
    alt Resize succeeds for current operation
        S-->>UI: Show Keep or Revert with 15-second timeout
        alt Keep
            UI->>S: Confirm current preview
            S->>S: Persist confirmed configuration
        else Revert or timeout
            S->>D: Restore previous native geometry
            S->>S: Restore previous state
        end
    else Resize or rollback failure
        S->>S: Roll back and stop if recovery cannot restore resources
        S-->>UI: Report current failure
    end
```

## Change and verification boundaries

Persist only confirmed settings; configuration changes cancel pending picker/input work. Keep native buffer dimensions, transformed layout and hit mapping consistent. Signal-mode support remains OEM-dependent; resolution/Fit combinations require explicit verification, not inference from a mode list.

See [requirements and explicit gaps](../../requirements.json). Diagram arrows
describe current responsibilities/intended paths, not successful runtime verification.
