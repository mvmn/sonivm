package x.mvmn.sonivm.ui.retro;

import java.awt.image.BufferedImage;

/**
 * A {@link SkinImage} wrapping one source image: it owns the source reference, the current
 * {@link ColorAdjustment} parameters, and the lazily recomputed adjusted cache. {@link #get()}
 * recomputes only when the parameters changed since the last computation, so slider drags do no
 * work for intermediate values that are never painted.
 * <p>
 * Invariants: the source image is never mutated (the paint path is read-only, and the only
 * in-place pixel mutation in the retro UI runs at build time, before wrapping); the cache is
 * always recomputed <em>from the original source</em>, never from an already-adjusted image, so
 * adjustments never compound. Under concurrent {@link #get()} calls a stale parameter set may be
 * computed once — harmless, since consumers read the volatile cache reference and paint on the EDT.
 */
public final class ImageAdjuster implements SkinImage {

	private final BufferedImage source;
	private volatile ColorAdjustment params;
	private volatile BufferedImage cached;
	private volatile ColorAdjustment cachedParams;
	private volatile Runnable onChange;

	public ImageAdjuster(BufferedImage source, ColorAdjustment initial) {
		this.source = source;
		this.params = initial != null ? initial : ColorAdjustment.identity();
	}

	@Override
	public BufferedImage get() {
		ColorAdjustment p = params;
		BufferedImage c = cached;
		if (c == null || !p.equals(cachedParams)) {
			c = SkinImageProcessor.adjust(source, p);
			cached = c;
			cachedParams = p;
		}
		return c;
	}

	@Override
	public int getWidth() {
		return source.getWidth();
	}

	@Override
	public int getHeight() {
		return source.getHeight();
	}

	public BufferedImage getSource() {
		return source;
	}

	public ColorAdjustment getParams() {
		return params;
	}

	/** Sets the callback fired when {@link #setParams} changes the adjustment (owner repaint). */
	public void setOnChange(Runnable onChange) {
		this.onChange = onChange;
	}

	/**
	 * Updates the parameters and invalidates the cache (recomputed lazily on the next {@link #get()}).
	 * The owner callback fires only when the value actually changed.
	 */
	public void setParams(ColorAdjustment newParams) {
		ColorAdjustment p = newParams != null ? newParams : ColorAdjustment.identity();
		if (p.equals(this.params)) {
			return;
		}
		this.params = p;
		Runnable callback = onChange;
		if (callback != null) {
			callback.run();
		}
	}
}
