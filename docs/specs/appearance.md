# Feature Specification: Controller appearance

**Status**: In development

**Input**: Follow Android or choose a fixed palette on the phone and monitor.

## User Scenarios & Testing

### User Story 1 - Choose a readable appearance (Priority: P1)

**Independent Test**: Search Settings for `theme`, choose each appearance, and
compare the phone and monitor before and after reconnecting.

**Acceptance Scenarios**:

1. **Given** no saved choice or an unknown value, **When** Appearance opens,
   **Then** Follow system is checked and Android selects the current colors.
2. **Given** a running desktop, **When** a fixed theme is selected on either
   surface, **Then** both controllers repaint and retain the current displays,
   layout, managed apps, menus and input ownership.
3. **Given** Appearance was opened from Settings search, **When** the user goes
   Up, **Then** the prior search and scroll position are still available.
4. **Given** a saved choice, **When** either controller is recreated or a monitor
   reconnects, **Then** that choice applies to the new surface.
5. **Given** Follow system, **When** Android changes between light and dark,
   **Then** the controllers update in place, showing Light or the night palette.
6. **Given** a fixed selection, **When** Android changes mode,
   **Then** the controller keeps its palette. Switching back to Follow system
   immediately resolves the current Android setting even if the colors match.
7. **Given** Follow system, **When** When system is dark is set to Dark,
   **Then** Android light mode keeps Light and Android dark mode applies that
   palette. A fixed theme hides this group and preserves its choice.

### Edge Cases

- Settings works without a connected monitor. A later connection takes the
  current choice.
- App pixels, the Android keyboard and the phone-screen-off recovery overlay
  retain their existing appearance. Fit bars remain black.

## Experience review

The same Appearance row and native radio choices are available on both
surfaces. The radio list stays open so each choice can be compared immediately.
See the [change record](../changes/appearance-and-guide.md).

## Architecture links

[Shared controller ownership and appearance flow](../architecture/features/controller-ui.md).

## Requirements

### Functional Requirements

- **FR-046** (DX-APPEARANCE-001): Persist and apply one appearance to DexDroid
  chrome on both controllers without mutating desktop geometry or app state.

### Key Entities

- **Appearance**: Follow system or a fixed Dark, Dim dark or Light palette.

## Success Criteria

- Settings search opens Appearance and shows one checked choice.
- Changing appearance leaves active native displays and menu navigation intact.
- All three palettes retain readable guides, controls and current values.

## Assumptions

- Android night mode defaults to Dim dark, including for invalid night choices.
  Daytime and undefined modes resolve
  to Light. Appearance is independent of monitor profiles.
  Unavailable choices use the defaults on read and are never rewritten on launch.
