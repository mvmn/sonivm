package x.mvmn.sonivm.ui.retro;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Single source of truth for the {@link ColorAdjustment} applied to skin-derived imagery, plus a
 * registry of {@link ImageAdjuster}s (each holding its owner's repaint callback) to notify when the
 * adjustment changes. The adjustment dialog and the retro UI factory depend only on this service —
 * never on each other.
 * <p>
 * {@link #setColorAdjustment} updates the current state, propagates the new parameters to every
 * registered adjuster (each firing its own owner callback on actual change), and notifies
 * additional listeners (e.g. the persistence hook that saves the adjustment on change).
 */
public final class SkinAdjustmentService {

	private volatile ColorAdjustment current;
	private final List<ImageAdjuster> adjusters = new CopyOnWriteArrayList<>();
	private final List<Consumer<ColorAdjustment>> listeners = new CopyOnWriteArrayList<>();

	public SkinAdjustmentService(ColorAdjustment initial) {
		this.current = initial != null ? initial : ColorAdjustment.identity();
	}

	public ColorAdjustment current() {
		return current;
	}

	/**
	 * Registers an adjuster for the given source image, initialized with the current adjustment.
	 * The adjuster is included in all subsequent {@link #setColorAdjustment} notifications until
	 * {@link #unregister} or {@link #clear} removes it.
	 */
	public ImageAdjuster register(BufferedImage source, Runnable onChange) {
		ImageAdjuster adjuster = new ImageAdjuster(source, current);
		adjuster.setOnChange(onChange);
		adjusters.add(adjuster);
		return adjuster;
	}

	public void setColorAdjustment(ColorAdjustment adjustment) {
		ColorAdjustment p = adjustment != null ? adjustment : ColorAdjustment.identity();
		current = p;
		for (ImageAdjuster adjuster : adjusters) {
			adjuster.setParams(p); // fires each owner's callback on actual change
		}
		for (Consumer<ColorAdjustment> listener : listeners) {
			listener.accept(p);
		}
	}

	/** Adds a listener notified on every {@link #setColorAdjustment} (used for persistence). */
	public void addListener(Consumer<ColorAdjustment> listener) {
		listeners.add(listener);
	}

	public void unregister(ImageAdjuster adjuster) {
		adjusters.remove(adjuster);
	}

	/** Removes all registered adjusters — e.g. when a skin rebuild disposes the windows they serve. */
	public void clear() {
		adjusters.clear();
	}

	public int getAdjusterCount() {
		return adjusters.size();
	}
}
