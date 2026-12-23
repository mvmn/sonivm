# Design: Retro UI Color Adjustment

## Context

See proposal.md — Why. The relevant current state (verified in code):

- `RetroUIFactory.loadImage` (RetroUIFactory.java:927) is the single choke point for all skin imagery: ZIP bytes → `ImageIO.read` (with a BMP EOF-retry crutch) → `BufferedImage`. All sprite slicing (`ImageUtil.subImageOrBlank`), ARGB conversion (`ImageUtil.convert`), and holder assignment happen after it.
- Images are captured at window-build time: `RasterGraphicsWindow.backgroundImage`/`transparencyMask` fields and `RasterUIComponent.image` (a `final` field, getImage() at RasterUIComponent.java:32). There is no image-changed notification today.
- `ImageUtil.subImageOrBlank` returns `sourceImage.getSubimage(...)` **by default — a view sharing the sheet's raster** (ImageUtil.java:71–84); `convert` and the `newImage=true` path make independent copies.
- The paint path only reads held images: the window's transparency-mask application is Graphics-composite based and non-destructive (RasterGraphicsWindow.java:178); the only in-place pixel mutation (`ImageUtil.applyTransparencyMask`) runs at build time. `RasterGraphicsWindow` already repaints single component regions via `repaintChildComponent` (RasterGraphicsWindow.java:198), and components already repaint through it for state changes (RasterUIComponent.java:66).
- Composite components exist: `RasterUIToggleButton` holds four state images and composites the selected one onto its base at refresh time (RasterUIToggleButton.java:30–36).
- `SonivmUI` constructs `new RetroUIFactory()` directly (SonivmUI.java:113, marked `// TODO: inject`); a skin-change path (`onRetroUiSkinChange`) already rebuilds windows from a new ZIP.
- Constraints: Java 8 (`java.version=1.9`), Spring Boot 2.5, no new dependencies allowed by project convention, no existing UI test infrastructure. Skin sheets are small (MAIN.BMP is 275×116 ≈ 32k px).

## Goals / Non-Goals

**Goals**

- Identity adjustment renders pixel-identical to current behavior (zero-risk default path).
- Live adjustment without window rebuild, re-slicing, or playback disturbance.
- A headless-testable core: the pixel pipeline, the adjuster cache, and the notification service are pure or nearly so.
- Existing window lifecycle, skin-swap rebuild path, and all non-skin imagery untouched.

**Non-Goals**

- No changes to skin loading formats (ZIP/WSZ/BMP parsing) or the skin-swap rebuild path.
- No per-image or per-window adjustments — one global adjustment.
- No presets, saved profiles, or per-skin adjustment memory (possible follow-ups).
- No adjustment of non-skin imagery (app icon, artwork). Programmatically rendered text/LED canvases are never recolored as imagery, but the skin-derived colors they consume (playlist, now-playing text/background) do follow the adjustment — see Decision 8.
- No new dependencies, no UI framework changes, no EDT-blocking work.

## Decisions

### 1. Provider seam (`SkinImage`) instead of a `BufferedImage` subclass or eager pre-processing

`BufferedImage` is a concrete class, so a wrapper cannot be passed where one is expected unless it *is* one. Subclassing `BufferedImage` would require materializing processed pixels into its own raster eagerly (a lazy backing via custom `Raster`/`SampleModel` is slow per-pixel and misbehaves in `getScaledInstance`/`ImageIO.write`/`createGraphics` fast paths) — buying type compatibility for nothing. Eager pre-processing at `loadImage` cannot support live changes without re-running derivations.

**Chosen**: a thin `SkinImage` interface (`BufferedImage get(); int getWidth(); int getHeight();` + `static of(BufferedImage)`) held by components/windows. `ImageAdjuster implements SkinImage` — it owns the source reference, current params, and the cached processed image; `get()` returns real pixels at paint time. Every consumption site (`drawImage`, `ImageUtil.*`, `getScaledInstance`) receives a genuine `BufferedImage`. `BufferedImage` remains the pixel currency everywhere below the seam; derivation ops keep their signatures.

### 2. Wrap per holder, after derivation — not at the source sheet

Because `subImageOrBlank` returns shared-raster views and `convert` copies, a sheet-level wrapper would not propagate to slices. Each holder (window background, mask, each component image, each state-variant image) gets an `ImageAdjuster` wrapping **the image that holder actually holds** — view or copy alike; processing only reads pixels, so both are safe sources. A parameter change then needs no re-derivation: each adjuster recomputes its own image.

### 3. `SkinAdjustmentService` as a typed registry, not dialog-in-loader or a generic event bus

Injecting the dialog into skin loading inverts the dependency (loader knows a UI consumer; factory tests need the dialog; dialog lifecycle tangles with windows). A generic bus (Guava/Spring events) adds topics, threading rules, and unsubscribe lifecycle for exactly one event type with one publisher and one subscriber family at app lifetime — and Spring events fit poorly while `RetroUIFactory` is `new`'d rather than injected.

**Chosen**: a plain `SkinAdjustmentService` holding the current `ColorAdjustment` (single source of truth), a `CopyOnWriteArrayList` of `(adjuster, repaint callback)` entries, and `setColorAdjustment(p)` → update state → `setParams` on every adjuster → fire callbacks. The dialog depends only on the service; the factory depends only on the service; they never see each other. The service is also the natural home for persistence and, if ever needed, the off-EDT processing worker. It is headless-testable (register a fake adjuster, fire, assert).

### 4. Lazy processing on paint, with a defined eager fallback

Skin sheets are small enough that a full HSL+contrast pass is a few milliseconds, and Swing coalesces `repaint()` calls so a slider drag paints once per EDT cycle. `ImageAdjuster.get()` therefore computes on demand when params changed since the last cache, avoiding wasted work on intermediate drag values.

**Fallback if drag ever stutters**: move the compute into `setParams` on an off-EDT latest-wins worker (generation counter, stale runs dropped) that swaps the cached reference; the wrapper shape and all call sites are unchanged. Decide by measurement, not upfront complexity.

### 5. Processor pipeline: HSL first, contrast LUT last, alpha preserved

`adjust(src, params)`: normalize to `TYPE_INT_ARGB` (loadImage can yield `TYPE_3BYTE_BGR` BMPs; downstream `convert` then becomes a no-op), per-pixel RGB→HSL → hue += shift, saturation/lightness adjusted → HSL→RGB, then contrast via a 256-entry per-channel LUT `v' = clamp((v/255 − 0.5)·f + 0.5)·255` with `f = 1 + contrast/100` ∈ [0, 2]. Alpha channel passes through untouched. Work on one `int[]` via `getRGB`/`setRGB`.

**Parameter mapping** (spec leaves ranges open; these are the chosen conventions): hue −180..+180 degrees; saturation and lightness −100..+100 as **additive deltas** on the 0..1 scale, clamped (predictable, symmetric); contrast −100..+100 as the factor above (−100 → flat mid-gray, +100 → 2× range). An RGB-space approximation was rejected: inaccurate, and the pixel budget allows exact HSL.

### 6. Component integration reuses existing repaint and refresh paths

Components hold `SkinImage` and `getImage()` delegates to it; the window paints `backgroundAdjuster.get()` / mask adjuster. Change notification: `service.register(source, component::repaint)` (→ existing `repaintChildComponent` region repaint) and `(source, window::repaint)` for backgrounds/masks. Composite components (toggle button) recomposite from adjusted inputs through their existing refresh method — the adjustment callback triggers the same refresh a state change triggers, so no new component logic. The adjuster itself stays Swing-free (cache + callback only) for testability.

### 7. Persistence through `PreferencesService`, restored before first build

Follows the existing `lookAndFeel`/`eqGain` pattern: `getSkinColorAdjustment`/`setSkinColorAdjustment` (four ints), saved on change, loaded at startup **before** the first UI build so the stored look applies from the first frame (spec: no unadjusted flash). Stale/missing key → identity.

### 8. Skin-derived text/background colors ride the same pipeline through a per-build applier

The playlist table, the playlist frame background, and the now-playing (scrolling) text consume colors sampled from the skin's font regions and read from the playlist INI — not imagery, so the `SkinImage`/`ImageAdjuster` seam does not reach them. Rather than a second adjustment mechanism, `SkinImageProcessor.adjustColor` applies the exact same HSL+contrast steps to a single `Color` (shared `adjustRgb` helper, alpha preserved), so colors shift identically to pixels. `SkinUIColorApplier` holds the raw (`base*`) colors plus references to the affected widgets, derives the adjusted set on demand, and pushes it in place: table/header/selection + panel widgets, `RasterFrameWindow.setBackgroundColor` (coalesced re-render), `RasterUITextComponent.setColors` (re-render), and a mutable `PlaylistColors.update` read by the current-track renderer. The factory registers one applier per build via `SkinAdjustmentService.registerColorConsumer`; that registry shares the adjusters' per-build lifecycle (cleared by `clear()` on rebuild), so a skin swap never leaves a stale applier. Derivation (darkest-vs-brightest choice, INI overrides, contrast guarantees) still runs on the raw colors; only the final set is adjusted, so the guarantee logic is unchanged and adjustments never compound.

## Risks / Trade-offs

- [Lazy-on-EDT processing stutters on unusually large sheets] → sheets are bounded by the skin format (275×116 windows + strips); measure during drag; fall back to the off-EDT latest-wins worker (Decision 4) without changing shapes.
- [Shared-raster `getSubimage` views could go stale if a source were mutated in place later] → invariant: the paint path is read-only (verified above) and the adjuster never mutates its source; the only in-place mutation runs at build time, before wrapping. Document the invariant next to `ImageAdjuster`.
- [Reprocessing from an already-processed image would compound quality loss] → the adjuster always retains the original source reference; cache invalidation recomputes from source only.
- [Composite components might cache a stale composite] → recomposite goes through the existing refresh method triggered by the adjustment callback; covered by a headless test on a fake window.
- [Alpha fringing from mishandled ARGB] → non-premultiplied `TYPE_INT_ARGB` int[] space, alpha untouched; unit-tested (transparent stays transparent, partial edges keep alpha).
- [No UI test infrastructure] → pure-core unit tests (processor pixels, adjuster cache/invalidation, service notification, composite refresh) + a manual verification checklist for dialog/repaint/persistence; the golden `PlaybackControllerImpl` suite is untouched.

## Migration Plan

Additive feature with an identity default: no data migration, no behavior change until a user sets an adjustment. Rollback is a straight revert; a stale persisted adjustment key after rollback is inert.