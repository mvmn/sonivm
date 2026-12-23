# Tasks: Retro UI Color Adjustment

## 1. Core model and pixel pipeline

- [x] 1.1 Create the `ColorAdjustment` value model (hue shift, saturation, lightness, contrast as bounded integers; identity default; value equality; clamping on construction). Verify: unit tests cover identity, each parameter's range clamping at both bounds, and value equality/hashing; `mvn test` passes.
- [x] 1.2 Implement `SkinImageProcessor.adjust(BufferedImage, ColorAdjustment)`: normalize to `TYPE_INT_ARGB`, per-pixel HSL pipeline (hue rotation, additive saturation/lightness deltas), per-channel contrast LUT, alpha untouched. Verify: unit tests assert identity is pixel-identical, a known pixel rotates to the expected hue, saturation/lightness move in the defined direction, contrast expands/flattens around mid-gray, and transparent/partially transparent pixels keep their alpha; `mvn test` passes.

## 2. Provider seam, adjuster, and adjustment service

- [x] 2.1 Create the `SkinImage` provider interface (`get()`, `getWidth()`, `getHeight()`, `of(BufferedImage)`) and `ImageAdjuster` implementing it: owns the source reference (never mutated), current params, and lazily recomputed cache; `setParams` invalidates the cache and fires an owner callback. Verify: unit tests cover processed output, cache reuse across repeated `get()` with unchanged params, recomputation from the original source after `setParams` (no compounding), and dimensions matching the source; `mvn test` passes.
- [x] 2.2 Create `SkinAdjustmentService`: current-adjustment state, registry of `(adjuster, repaint callback)` entries, and `setColorAdjustment` that updates state, propagates params to every adjuster, and fires every callback. Verify: unit tests cover registration, notification of all adjusters on change, callback firing, and `current()` reflecting the latest value; `mvn test` passes.

## 3. Retro UI integration

- [x] 3.1 Swap the image seam in `RasterUIComponent` and `RasterGraphicsWindow`: hold `SkinImage` (background, transparency mask, component and state-variant images), fetch pixels via `get()` at paint time, and route composite-component refresh (toggle button states) through the existing refresh path so it recomposites from adjusted inputs. Verify: a headless paint test asserts identity-adjustment rendering is pixel-identical to current rendering for a representative component and window background; a composite test asserts a state recomposite uses adjusted inputs; `mvn test` passes.
- [x] 3.2 Wire `RetroUIFactory` to the service: register an `ImageAdjuster` for each derived skin image with its owner's repaint callback (`component::repaint` / `window::repaint`), and initialize new adjusters from the service's current adjustment at build time. Verify: a factory-level test (or fake-window harness) asserts every registered holder's image passes through an adjuster and that a service change repaints without rebuilding windows; `mvn test` passes.
- [x] 3.3 Construct the `SkinAdjustmentService` in `SonivmUI`, pass it to the factory and the dialog, and load the stored adjustment from preferences before the first UI build. Verify: startup with a stored adjustment renders adjusted from the first frame (manual check against the identity path); `mvn test` passes.

## 4. Adjustment dialog and persistence

- [x] 4.1 Create the "Retro UI → Colors" dialog: four sliders (hue −180..+180, saturation −100..+100, lightness −100..+100, contrast −100..+100) initialized from the service's current adjustment, a reset action, and live application via `setColorAdjustment` on slider change. Verify: manual check — dragging a slider updates visible retro UI windows live without rebuild, window position/size and playback are undisturbed, and the UI stays responsive during continuous drag; reopening the dialog shows the last applied values; `mvn test` passes.
- [x] 4.2 Add `getSkinColorAdjustment`/`setSkinColorAdjustment` to `PreferencesService` (+ impl), persisting the four integers, saved on change and restored at startup. Verify: unit tests cover round-trip and missing-key→identity; manual check — set an adjustment, restart, and the stored look applies with no unadjusted flash; `mvn test` passes.

## 5. Integration verification

- [ ] 5.1 Run the full suite and the end-to-end manual checklist spanning groups 1–4: identity default renders pixel-identically; hue/saturation/lightness/contrast each visibly adjust all skin-derived imagery consistently across every retro UI window (backgrounds, masks, button states, number strips); transparency preserved with no fringing; live drag stays responsive; playback unaffected; adjustment survives restart; a skin switch renders the new skin with the current adjustment; non-skin imagery (app icon, artwork, programmatic text/LED) is unchanged. Verify: `mvn test` green and every checklist item observed.

## 6. Skin-derived UI colors (playlist + now-playing)

- [x] 6.1 Extend the adjustment to skin-derived text/background colors: add `SkinImageProcessor.adjustColor` (single-color pipeline sharing the `adjustRgb` helper, alpha-preserving, identity no-op) and a per-build color-consumer registry on `SkinAdjustmentService` (`registerColorConsumer`, notified on change, cleared by `clear()` alongside the adjusters). Verify: unit tests cover identity/null, hue rotation, alpha preservation, exact agreement with the 1×1 image pipeline, consumer notification, and clearing on `clear()`; `mvn test` passes.
- [x] 6.2 Add in-place color seams and the applier: `RasterFrameWindow.setBackgroundColor` (coalesced re-render), `RasterUITextComponent.setColors` (re-render), mutable `RetroUIPlaylistWindow.PlaylistColors.update`, and `SkinUIColorApplier`, which derives the adjusted set from the raw colors and pushes it into the playlist table/header/selection, panel widgets, frame background, now-playing text, and `PlaylistColors`. Verify: applier unit tests cover identity (base colors), adjusted (adjusted colors, distinct from base), and repeat-apply no-op; existing seam tests stay green.
- [x] 6.3 Wire `RetroUIFactory`: derive raw (`base*`) text/playlist colors, apply the current adjustment at build time, and register one `SkinUIColorApplier` per build via `registerColorConsumer` so the playlist table, frame background, and now-playing text follow dialog changes live and are dropped on skin rebuild. Verify: `mvn compile` and the retro test suite green.

## Workflow follow-up

- Review the change (`openspec verify` or a read-through) before archiving; archive only on explicit user request.