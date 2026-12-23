package x.mvmn.sonivm.ui.retro.rasterui;

import java.awt.image.BufferedImage;

import lombok.Getter;
import lombok.Setter;
import x.mvmn.sonivm.ui.retro.SkinImage;

public class RasterUIBooleanIndicator extends RasterUIComponent {

	protected final SkinImage imageActive;
	protected final SkinImage imageInactive;
	@Getter
	@Setter
	protected volatile boolean active = false;

	public RasterUIBooleanIndicator(RasterGraphicsWindow parent, BufferedImage imageActive, BufferedImage imageInactive) {
		super(parent, imageActive);
		this.imageActive = registerSkinImage(imageActive);
		this.imageInactive = registerSkinImage(imageInactive);
	}

	public RasterUIBooleanIndicator(RasterGraphicsWindow parent, BufferedImage imageActive, BufferedImage imageInactive, int x, int y) {
		super(parent, imageActive, x, y);
		this.imageActive = registerSkinImage(imageActive);
		this.imageInactive = registerSkinImage(imageInactive);
	}

	@Override
	public BufferedImage getImage() {
		return (active ? imageActive : imageInactive).get();
	}
}
