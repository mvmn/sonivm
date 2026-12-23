# retro-ui-color-adjustment Spec Delta

## Purpose

Defines the runtime color-adjustment behavior of the retro UI: how skin imagery and skin-derived text/background colors are adjusted (hue, saturation, lightness, contrast), how adjustments preview live while the user drags sliders, and how the chosen adjustment is persisted across sessions.

## ADDED Requirements

### Requirement: Color Adjustment Model

The system SHALL represent a color adjustment as four integer parameters — hue shift, saturation, lightness, and contrast — each with a defined range, and SHALL treat the all-default (identity) adjustment as producing no visual change.

#### Scenario: Default adjustment is identity

- **WHEN** the application starts with no stored adjustment
- **THEN** all retro UI imagery renders exactly as the skin defines it, pixel-identical to unadjusted rendering

#### Scenario: Parameter bounds are enforced

- **WHEN** an adjustment parameter is set through the UI
- **THEN** the value remains within its defined range for that parameter

### Requirement: Skin Image Adjustment Application

The system SHALL apply the current color adjustment to all imagery derived from skin files — backgrounds, transparency masks, sprite sheets and their cut slices, number strips, and per-state button images — consistently and with transparency preserved.

#### Scenario: Hue rotation recolors skin imagery

- **WHEN** the hue shift is changed
- **THEN** the colors of all skin-derived imagery rotate by that angle, applied uniformly across every retro UI window

#### Scenario: Saturation and lightness adjust as defined

- **WHEN** saturation is decreased
- **THEN** skin colors desaturate toward gray, and when lightness is decreased
- **THEN** skin imagery darkens, each independent of the other parameters

#### Scenario: Contrast expands tonal range

- **WHEN** contrast is increased
- **THEN** the tonal range of skin imagery expands around mid-gray, and decreasing it flattens the range

#### Scenario: Transparency is preserved

- **WHEN** any adjustment is applied
- **THEN** fully transparent regions remain fully transparent and partially transparent edges keep their alpha, with no color fringing introduced

#### Scenario: Derived sprites stay consistent

- **WHEN** an adjustment is applied
- **THEN** sprites cut from the same sheet (button released/pressed states, title bar active/inactive variants, digit strips) and the windows' transparency masks are adjusted consistently, so no mismatched pieces appear

### Requirement: Skin-derived UI colors

The system SHALL apply the current color adjustment to text and background colors derived from skin files — including colors sampled from the skin's font/text regions and colors read from the skin's playlist definitions — updating them in place across the playlist table, the playlist window frame background, and the now-playing (scrolling track name) text without rebuilding windows.

#### Scenario: Playlist and now-playing colors follow the adjustment

- **WHEN** the adjustment is changed
- **THEN** the playlist table's text, background, selection, and header colors, the playlist window frame background, and the now-playing text's background and font colors update to their adjusted values in place, with windows keeping their position, size, and open/closed state

#### Scenario: Colors use the same pipeline as imagery

- **WHEN** an adjustment is applied
- **THEN** skin-derived text and background colors are transformed by the same hue, saturation, lightness, and contrast steps as skin imagery, so they stay visually consistent with the adjusted skin

### Requirement: Live Preview

The system SHALL apply adjustment changes to visible retro UI windows immediately while they remain open, without rebuilding or tearing down windows and without disturbing playback.

#### Scenario: Visible update without window rebuild

- **WHEN** an adjustment parameter is changed while retro UI windows are visible
- **THEN** the windows' imagery updates in place, keeping their position, size, and open/closed state

#### Scenario: Playback unaffected

- **WHEN** an adjustment is changed while a track is playing
- **THEN** playback continues without interruption or state change

#### Scenario: Continuous drag stays responsive

- **WHEN** the user drags a slider continuously
- **THEN** the UI remains responsive and displayed imagery tracks the slider without freezing or tearing

### Requirement: Adjustment Dialog

The system SHALL provide a dialog, reachable from the application UI, exposing one slider per adjustment parameter plus a reset action, initialized from the current adjustment.

#### Scenario: Opening the dialog reflects current state

- **WHEN** the user opens the colors dialog
- **THEN** each slider's position matches the currently applied adjustment

#### Scenario: Reset restores identity

- **WHEN** the user activates reset
- **THEN** all parameters return to their defaults and imagery returns to pixel-identical unadjusted rendering

#### Scenario: Dialog and windows stay in sync

- **WHEN** an adjustment is changed from the dialog
- **THEN** reopening the dialog later shows the same values as those last applied

### Requirement: Adjustment Persistence

The system SHALL persist the user's color adjustment across application restarts and reapply it automatically at startup, before the first frame is rendered.

#### Scenario: Adjustment survives restart

- **WHEN** an adjustment is set and the application is restarted
- **THEN** the stored adjustment is applied automatically, with no visible flash of unadjusted imagery

#### Scenario: Unset adjustment defaults to identity

- **WHEN** no adjustment has ever been stored
- **THEN** the identity adjustment is used

### Requirement: Adjustment Scope Boundary

The system SHALL limit color adjustment to imagery and colors derived from skin files, leaving non-skin imagery unchanged, and SHALL apply the current adjustment to newly loaded skins.

#### Scenario: Non-skin imagery is unaffected

- **WHEN** an adjustment is applied
- **THEN** the application icon and track artwork render unchanged, and programmatically rendered text and indicator graphics are not recolored as skin imagery

#### Scenario: Skin switch keeps the adjustment

- **WHEN** the user switches to a different skin while an adjustment is active
- **THEN** the new skin's imagery renders with the currently applied adjustment