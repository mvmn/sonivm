package x.mvmn.sonivm.ui.retro;

import java.awt.image.BufferedImage;

/**
 * A provider of skin-derived imagery for the retro UI: pixels and dimensions are fetched at
 * paint time via {@link #get()}, so an implementation can swap the imagery in place (e.g. when a
 * {@link ColorAdjustment} changes) without holders or windows being rebuilt. {@link BufferedImage}
 * remains the pixel currency below this seam — every consumer receives a genuine image.
 */
public interface SkinImage {

	BufferedImage get();

	int getWidth();

	int getHeight();

	/** Wraps a fixed {@link BufferedImage} that never changes (raw skin slices, programmatic canvases). */
	static SkinImage of(BufferedImage raw) {
		return new RawSkinImage(raw);
	}

	final class RawSkinImage implements SkinImage {

		private final BufferedImage raw;

		public RawSkinImage(BufferedImage raw) {
			this.raw = raw;
		}

		@Override
		public BufferedImage get() {
			return raw;
		}

		@Override
		public int getWidth() {
			return raw.getWidth();
		}

		@Override
		public int getHeight() {
			return raw.getHeight();
		}
	}
}
