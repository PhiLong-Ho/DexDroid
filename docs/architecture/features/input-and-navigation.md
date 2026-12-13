# Touchpad, monitor input, gestures and search

[Code map and atlas](../README.md) | [Owning contract](../../specs/input-and-navigation.md)

## Scope and source

The phone Pad recognizes gestures; SessionService arbitrates phone and physical input. MonitorShell owns modal/edge/taskbar navigation. Complete native events cross the shell boundary; local monitor search edits its own field rather than mirroring arbitrary-app IME.

[Reserved taskbar](monitor-taskbar.md) separates full logical output from native
content: physical mapping and cursor use full output, app/pane injection admits
only the top content viewport. The bottom strip is shell-owned while edges are Off.

[Native monitor keyboard](native-monitor-keyboard.md) optionally configures each
managed app display. The Android IME receives these same mapped native events and
edits the focused app directly. IME insets stay inside that display; do not shrink
the whole host or change rotation/Fit mapping when the keyboard opens.

Source entry points: [MainActivity.kt](../../../app/src/main/kotlin/dev/dexdroid/MainActivity.kt); [SessionService.kt](../../../app/src/main/kotlin/dev/dexdroid/SessionService.kt); [MonitorShell.kt](../../../app/src/main/kotlin/dev/dexdroid/MonitorShell.kt); [Geometry.kt](../../../app/src/main/kotlin/dev/dexdroid/Geometry.kt); [InputEvents.kt](../../../app/src/main/kotlin/dev/dexdroid/InputEvents.kt); [MonitorSearchKeyboard.kt](../../../app/src/main/kotlin/dev/dexdroid/MonitorSearchKeyboard.kt). Read current symbols and requirement checks
before changing behavior; this page is a high-level map, not an exhaustive call graph.
Custom cursor idleness is modeled by [PointerIdle.kt](../../../app/src/main/kotlin/dev/dexdroid/PointerIdle.kt);
SessionService owns its main-thread deadline, fade and rendering lifetime.
The shared Pointer size panel writes the service's bounded size preference. A
[PointerGlyph](../../../app/src/main/kotlin/dev/dexdroid/PointerGlyph.kt) draws
the same arrow silhouette in the menu preview and physical monitor overlay. The
overlay translates its tip to the existing mapped hit point, rotates it with the
desktop and scales it using the physical shorter edge. Its size does not enter
coordinate mapping, native injection or idle timing.
Raw Pad contacts retain an opaque hold identity until final release/cancel,
independently of recognizer resets and injected/controller contacts. An old Pad
cannot release a newer hold, including after service recreation. The final
release starts the idle deadline; new pointer input cancels the fade and restores
full opacity before delivering the original event. Expiry and animation completion
require the current activity revision, service generation, display, monitor and
cursor identity. Stop, reconfiguration and physical-touch takeover clear leases
and callbacks. These visual operations enqueue no privileged input work; keyboard
and status updates do not extend idleness. Android's native mouse cursor is outside
this policy.

## Component overview

```mermaid
flowchart TB
    Pad[Phone Pad recognizer] --> Owner[Session input ownership]
    Pad --> Lease[Owner-token raw Pad hold]
    Lease --> Idle[PointerIdle activity revision and contact leases]
    Owner --> Idle
    Idle --> Timer[One service main-thread deadline]
    Timer --> Cursor[Current monitor arrow size and opacity]
    Size[Shared Pointer size panel] --> Pref[Session pointer-size preference]
    Pref --> Cursor
    Monitor[Monitor touch, mouse and keyboard] --> Modal{Menu, taskbar or edge navigation?}
    Modal -->|Yes| Shell[MonitorShell and local search keyboard]
    Shell --> Editor[Apps search: editable selection and native text keys; no system IME input connection]
    Modal -->|No| Owner
    Owner --> Geometry[Rotation, Fit and pane mapping]
    Geometry --> Dispatch[Session dispatch or bounded split input]
    Bridge -.-> Validation[ShellCommandResult validates exit and line-leading errors]
    Dispatch --> Bridge[Shell event relay]
    Bridge -->|Android 11 Single monitor touch| SingleTouch[Read-only top task and native window check]
    SingleTouch --> App[Native app input window]
    Bridge --> Legacy[Android 11 Split input and keyboard readiness]
    Legacy --> App[Native app input window]
    Bridge -->|Modern Android| App
    App -->|Rejected initial DOWN only| Modern[ModernInputWindow stable owned target and current windows]
    Modern -->|Confirmed pending| Cancel[Cancel injected verifier contact and suppress remaining stream]
    Modern -->|Ready or unknown or stale| Error[Explicit input failure]
    Cancel --> Retry[Existing retry status; fresh contact only]
```

## Representative sequence

```mermaid
sequenceDiagram
    participant Physical as Physical monitor input
    participant M as MonitorShell
    participant S as SessionService
    participant D as Owned shell helper
    Physical->>M: DOWN or native key
    alt Menu or edge owns stream
        M->>S: Cancel competing app input before navigation
        M->>M: Consume contact through release and no click-through
        opt Search editor active
            M->>M: Local keys or native hardware keys edit query without system IME connection
        end
    else App contact
        M->>S: Route physical contact
        S->>S: Cancel phone contact and capture target and geometry
        S->>S: Queue mapped DOWN then MOVE and UP or CANCEL
        alt Android 11 Single physical monitor touch
            S->>S: Refuse new DOWN when congested and drop expired queued DOWN
            S->>D: Forward contact to the current display helper
            D->>D: Capture the visible top task within the original DOWN deadline
            D->>D: Join eligible dispatcher window to exact WMS owner, then recheck the top task
            alt The same native target is ready
                D->>S: Recheck the contact's cancellation revision before DOWN
                alt Contact is still authorized
                    D->>D: Submit original mapped DOWN once without focus change
                else Contact was canceled while pending
                    D->>D: Suppress DOWN and its continuation
                end
            else Changed target or missing evidence
                D->>D: Suppress this contact through release or cancellation
            end
            opt DOWN was admitted and a non-cancel continuation arrives
                D->>S: Recheck the same authorization before submitting the event
                alt Contact revoked
                    D->>D: Send one CANCEL with the last submitted pointer set
                else Contact still current
                    D->>D: Submit the continuation
                end
            end
        else Android 11 Split target changed or keyboard input
            S->>D: Forward app input through the pane owner
            D->>D: Focus existing owned task without Recents
            D->>D: Validate display, top task, component and UID
            D->>D: Check owned visible native window on worker
            alt Identity changed or window unavailable
                D->>D: Invalidate readiness and drop complete contact
            else Current target ready
                D->>D: Cache identity and inject input
            end
        end
        opt Android 12+ rejects initial DOWN
            D->>D: Capture target and current input windows
            D->>D: Verify unchanged owned target identity
            alt Stable identity and positively pending window
                D->>D: Cancel rejected contact with checked outcome
                D-->>S: Existing retry status and keep both panes
                D->>D: Suppress stream through release without replay
                opt Fresh DOWN succeeds later
                    D->>D: Refresh current task state on existing handler
                end
            else Ready, unknown or identity changed
                D-->>S: Explicit injection failure
            end
        end
        D-->>S: Injection outcome
    end
    opt Resize, navigation, dependency loss or Stop
        S->>D: Cancel held contacts and keys before handoff
        S->>S: Invalidate stale input ownership
    end
    opt Pointer idle
        S->>S: Final hold release arms five-second deadline
        S->>S: Require current activity revision, generation and monitor
        S->>S: Fade cursor for 200 ms, then hide
        Note over S,D: No injected input or shell work for hiding
    end
```

## Change and verification boundaries

Fit bars reject touches; physical contact wins over phone input and hides the pointer. Preserve pointer IDs, down-times, key ownership and cancellation ordering. Android 11 focus arbitration is separate from modern independent focus. The session rejects new legacy Single contacts when its shared queue reaches 32 entries. The dedicated Split queue has a 64-event bound.

[AppScrollPanel.kt](../../../app/src/main/kotlin/dev/dexdroid/AppScrollPanel.kt)
uses the same saved controls on both surfaces. The session checks the original
package, display, workspace and app owner on each write. In Split, the selection
generation advances when the selected pane changes. Returning to the same pane
does not restore the old editor. The gesture path keeps its own ownership and
cancellation rules.

```mermaid
sequenceDiagram
    participant P as Phone touchpad
    participant S as SessionService
    participant W as SplitWorkspace
    participant A as Pane helper
    P->>S: Recognize two-finger scroll at current cursor
    S->>S: Give monitor menus first access
    S->>W: Resolve occupied pane and its app bounds
    alt Eligible app content
        W-->>P: Capture fitted bounds, owner and app profile
        loop Captured phone scroll
            P->>W: Forward Swipe or Wheel to the captured pane
            W->>A: Map input to its native buffer
        end
        opt Resize, owner change or input takeover
            W->>A: Cancel a held Swipe on its original display
        end
    else Empty pane, divider or fitted bar
        W-->>P: Suppress the app gesture
    end
```

```mermaid
sequenceDiagram
    participant UI as Scrolling panel
    participant S as SessionService
    participant P as App preferences
    UI->>S: Capture named package, owner and selection generation
    UI->>S: Set one scrolling preference
    alt Owner and selection generation still match
        S->>P: Update the requested mode or speed
        S-->>UI: Refresh saved value
    else Owner or selection generation changed
        S-->>UI: Disable the stale editor and show how to reopen
    end
```

[LegacyInputWindow.kt](../../../app/src/main/kotlin/dev/dexdroid/LegacyInputWindow.kt)
focuses an existing task without Recents activation. Native child/Up/Back navigation
must preserve phone foreground choice; root exit clears only that pane. Readiness
queries remain off the UI thread. Legacy key admission does not require the ROM
FocusedWindows list to include the native display: targeted keys can be delivered
while it names only the phone. Keyboard input still focuses and revalidates the
owned task. Cancellation ownership uses the separate strict focused() predicate.
Single physical touch checks the opaque native window identity across dispatcher and
WindowManager dumps, then confirms the current display, task, component, and UID.
Its 500 ms admission budget starts with the original DOWN and includes time spent in
the session queue. [MonitorTouchReadback.kt](../../../app/src/main/kotlin/dev/dexdroid/MonitorTouchReadback.kt)
bounds local dumpsys waits and cleans up their private temporary output.
The helper checks a memory-only session callback immediately before DOWN and
again before each non-cancellation continuation. The callback is the decision
point for sending that event. Shared
cancellation retires completed pairs still in the queue as well as held contacts.
Once a DOWN is admitted, an obsolete queued continuation becomes CANCEL on that
same input route so a queued UP cannot complete a canceled press.

[ModernInputWindow.kt](../../../app/src/main/kotlin/dev/dexdroid/ModernInputWindow.kt)
and [ModernInputWindowState.kt](../../../app/src/main/kotlin/dev/dexdroid/ModernInputWindowState.kt)
diagnose only rejected initial DOWN on modern Android. They never focus a task or
cache readiness. Recognized complete display-window metadata plus stable top
task/component/UID allow pending recovery. Unknown/missing metadata stays fatal;
recovery before diagnosis may conservatively stay fatal too. A rejected DOWN can
retain dispatcher verifier state: cancel that exact injected stream before
suppressing its physical continuation, without replaying app input. Successful
fresh DOWN clears retry via the existing observer's current snapshot, not a cached
component. Stop releases per-helper state; resize first cancels app input.

MonitorShell's first Back hides served system IME and local keys and explicitly
focuses the non-editor root. Search query/editor survive; the next Back follows
the existing Activity/Presentation dispatch and menu stack. No global IME setting
or predictive-Back policy is changed. The noninteractive root disables default
focus highlight so retained focus cannot tint the composed desktop; actionable
controls retain normal feedback.

See [requirements and explicit gaps](../../requirements.json). Diagram arrows
describe current responsibilities/intended paths, not successful runtime verification.

## Debug-only rejected-DOWN capture

[ModernInputWindow](../../../app/src/main/kotlin/dev/dexdroid/ModernInputWindow.kt)
optionally reports its exact consumed target/window/target tuple to
[ModernInputDiagnostics](../../../app/src/debug/kotlin/dev/dexdroid/ModernInputDiagnostics.kt).
The latter is a development source, reflectively attached only in debug builds.
It binds one primary shell helper to one explicit synthetic API35 request and
accepts only the InputTest target, or partial null/exception paths. It never
changes classification, focuses, retries input or queries a second report.
The request/owner files are private local emulator diagnostics, not a product UI,
public evidence or persistent service. Other helpers/builds are unarmed. The
exclusive owner claim happens at create, before input; report I/O happens after
the relay's original routing/cancellation decisions. This may delay RPC return,
Stop or subsequent UP and is not timing-equivalence evidence. An expired,
missing, truncated or wrong-generation sample is inconclusive.

```mermaid
flowchart TB
    R[Private shell request: exact build and boot, nonce, owner, expiry] --> A[Debug-only primary helper attach]
    A --> C[Exclusive one-owner claim before input]
    D[Original rejected DOWN] --> Q[Original target, windows, inspect, target]
    C -.-> Q
    Q --> P[Original pending or fatal decision]
    Q -.-> M[One immutable sample, bounded report and sixteen events]
    P --> X[Original checked cancellation or original failure]
    X --> F[Relay finally after recycle]
    M -.-> F
    F --> O[Exclusive private sample and flush duration files]
    O --> H[Host binds source, APK, request, owner and outcome]
```

```mermaid
sequenceDiagram
    participant H as Private host wrapper
    participant D as Primary shell helper
    participant W as Original window source
    participant S as Debug-only sink
    H->>H: Guard exact emulator, boot, UID, source and APK
    H->>S: Stage owned finite request and nonce directory
    D->>S: Attach at create and claim sole owner
    D->>W: Original rejected DOWN then target, windows, target
    W-->>D: Original values or primary exception
    D->>S: Immutable consumed sample, no I/O
    D->>D: Original classification and checked cancellation, if pending
    D->>D: Recycle event objects
    D->>S: Finally flush without replacing primary result
    S-->>H: Sample, owner, request hash and flush interval
    H->>H: Collect and disable exact request
```

## Debug-only held-key diagnosis

[KeyDiagnostics](../../../app/src/main/kotlin/dev/dexdroid/KeyDiagnostics.kt)
records only synthetic fixture key sequences in debug builds, with128bounded
records including an explicit truncation marker. No text or unrelated window
names are recorded. This observes the existing routing; it does not fix the
Android11 hardware cancellation failure. Legacy focus diagnosis reuses the
existing dump; modern shell focus tracing is N/A. App queue and independent
fixture observations also run on the Android16 emulator.

```mermaid
flowchart TB
    C[Existing cancellation request] --> Q[Capture immutable pane and key ownership]
    Q --> W[Existing bounded worker queue]
    W --> D[Shell evaluates original routing guards]
    D -->|Legacy cancelled UP| F[Reuse existing focus dump and strict predicate]
    F -->|False| S[Record actual suppression and return]
    F -->|True| I[Original asynchronous injection]
    D -->|Other accepted event| I
    I --> A[Independent native fixture callback]
    A --> R[Existing report with instance and serial]
    R --> T[Original delivery assertions and deadline]
    T -->|Failure| E[Latch failure then independent late-release cleanup]
    Note[Missing or truncated trace is inconclusive<br/>Submission is not observed delivery]
```

```mermaid
sequenceDiagram
    participant M as App owner
    participant Q as Input worker
    participant D as Shell helper
    participant A as Native fixture
    participant T as Acceptance
    M->>M: Capture workspace, pane, display and held-key tuple
    M->>Q: Original cancellation enqueue
    Note over M,Q: Accepted cancellations still drain during detach
    Q->>D: Existing relayKey call
    opt Android11 cancelled UP
        D->>D: Original focused call once, reuse its dump
        D->>D: Record actual strict result
    end
    alt Existing guard suppresses
        D-->>Q: Original return, record suppression
    else Original route injects
        D->>A: Original async injection once
        D-->>Q: Record submission result or original error
        A-->>T: Existing report, instance/task/display/UID/serial and callbacks
    end
    T->>T: Original15second delivery assertion
    opt Assertion fails
        T->>T: Latch original failure and deadline report
        T->>M: Original close-menu and one late physical UP
        T->>Q: Existing fence and150ms no-duplicate observation
        T->>T: Rethrow primary failure, retain independent cleanup errors
    end
```

The fixture caches one initial task identity query in onCreate; later task freshness
still belongs to existing nativeReady checks. Lifecycle logs activate at the synthetic
key sequence and include independently available destroy callbacks. The fixture
retains the last32content-free lifecycle/focus/key callbacks per
instance. Sequence down-times and each event-time are fresh. During key acceptance,
reports from a different instance/task/display/UID or older serial cannot replace
the bound observation; these reported fields are diagnostic metadata, not sender
authentication. Callback retention is checked against the sequence baseline.
Missing/truncated evidence prevents a conclusive diagnosis, never converts a
failed assertion into a pass. Instrumented performance is diagnostic only.
