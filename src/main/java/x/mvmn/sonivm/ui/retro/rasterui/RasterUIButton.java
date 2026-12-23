package x.mvmn.sonivm.ui.retro.rasterui;

import java.awt.image.BufferedImage;

import x.mvmn.sonivm.ui.retro.SkinImage;
import x.mvmn.sonivm.ui.util.swing.ImageUtil;

public class RasterUIButton extends RasterUIComponent {

	protected final SkinImage imageReleased;
	protected final SkinImage imagePressed;

	public RasterUIButton(RasterGraphicsWindow parent, BufferedImage imageReleased, BufferedImage imagePressed, int x, int y) {
		super(parent, new BufferedImage(imageReleased.getWidth(), imageReleased.getHeight(), BufferedImage.TYPE_INT_ARGB), x, y);
		this.imageReleased = registerSkinImage(imageReleased);
		this.imagePressed = registerSkinImage(imagePressed);

		// Composite the initial state without going through repaint(): that would dispatch to
		// subclass overrides (e.g. RasterUIToggleButton.prepareImage) before subclass fields are
		// assigned.
		ImageUtil.drawOnto(super.image.get(), this.imageReleased.get(), 0, 0);
		super.repaint();
	}

	@Override
	public void repaint() {
		ImageUtil.drawOnto(super.image.get(), pressed && mouseInRange ? imagePressed.get() : imageReleased.get(), 0, 0);
		super.repaint();
	}
}
