# Proposal: Retro UI Color Adjustment

## Why

The retro UI renders WinAmp-style skin bitmaps exactly as shipped: there is no way to adapt a skin's palette to a user's display, theme, or taste without editing the skin files externally. Skin images are also captured at window-build time, so nothing about a skin's appearance can change at runtime today. Adding HSL + contrast adjustment with live slider preview makes every skin user-tunable, and — as a side effect — introduces the image-provider seam that makes retro UI imagery re-renderable without rebuilding windows (a prerequisite for future skin-appearance features).

## What Changes

- New immutable `ColorAdjustment` value model: hue shift, saturation, lightness, contrast (all integers, identity defaults).
- New pure `SkinImageProcessor`: per-image RGB→HSL conversion with hue/saturation/lightness adjustment, then a per-channel contrast LUT; alpha preserved; identity adjustment is a no-op copy.
- New `SkinImage` provider interface (pixels + dimensions, fetched at paint time) and `ImageAdjuster` implementation: wraps one source image, caches the processed version for the current adjustment, recomputes lazily on parameter change, and never mutates its source.
- New `SkinAdjustmentService`: single source of truth for the current adjustment plus a registry of adjusters with repaint callbacks; the adjustment dialog and the skin loader each depend on this service and never on each other.
- `RetroUIFactory` registers an `ImageAdjuster` for each derived skin image it produces; `RasterUIComponent` and `RasterGraphicsWindow` hold `SkinImage` instead of raw `BufferedImage` and fetch pixels via `get()` at paint time. Components that composite state images (e.g. toggle button on/off released/pressed) recomposite from adjusted inputs through their existing refresh path.
- New "Retro UI → Colors" dialog with four draggable sliders (Hue, Saturation, Lightness, Contrast) and a Reset action; changes apply live while dragging (Swing repaint coalescing + lazy processing keep drags smooth).
- Adjustment persisted through `PreferencesService` and restored at startup before the first UI build, so the saved look applies from the first frame.
- Scope boundary: only images derived from skin files are adjustable. Skin swaps continue to rebuild windows (new assets/geometry); non-skin imagery (app icon, track artwork, programmatically rendered text/LED indicators) is untouched.
- No new dependencies; Java 8 compatible; rendering is pixel-identical to today when the adjustment is identity.

## Capabilities

### New Capabilities

- `retro-ui-color-adjustment`: Runtime color adjustment (HSL + contrast) of retro UI skin images, live slider-driven preview, and persistence of the user's adjustment.

### Modified Capabilities

- None. Existing `test-coverage` and `mutation-testing` capabilities are unaffected (this change adds no requirements to them and does not touch `PlaybackControllerImpl`).

## Impact

- **Code**: new classes under `x.mvmn.sonivm.ui.retro` (`ColorAdjustment`, `SkinImageProcessor`, `SkinImage`, `ImageAdjuster`, `SkinAdjustmentService`, colors dialog); modifications to `RetroUIFactory` (adjuster registration), `RasterUIComponent` / `RasterGraphicsWindow` and state-variant components (hold `SkinImage`, fetch at paint), `PreferencesService` + impl (adjustment persistence), `SonivmUI` / menu bar (dialog entry point, startup restore).
- **Behavior**: default (identity) adjustment renders pixel-identical to current behavior; no change for users who never open the dialog.
- **Dependencies**: none added (Spring, Lombok, commons-io, ini4j, zip4j already present; plain Swing for the dialog).
- **Resources**: one cached processed `BufferedImage` per registered image holder (trivial at skin sizes — MAIN.BMP is 275×116); sources remain views/copies exactly as today.
- **Tests**: no existing test suite covers the retro UI; the processor, adjuster, and service are designed as pure/headless-testable units. The `PlaybackControllerImplGoldenTest` suite is unaffected.