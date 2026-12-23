package x.mvmn.sonivm.ui.retro.rasterui;

import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.awt.image.BufferedImage;
import java.util.concurrent.CopyOnWriteArrayList;

import x.mvmn.sonivm.ui.retro.SkinAdjustmentService;
import x.mvmn.sonivm.ui.retro.SkinImage;

public class RasterUIComponent implements MouseListener, MouseMotionListener {

	protected final SkinImage image;
	protected final RasterGraphicsWindow parent;
	protected volatile int x = 0;
	protected volatile int y = 0;
	protected volatile boolean pressed;
	protected volatile boolean mouseInRange;

	protected final CopyOnWriteArrayList<Runnable> listerens = new CopyOnWriteArrayList<>();
	protected final CopyOnWriteArrayList<Runnable> doubleClickListeners = new CopyOnWriteArrayList<>();

	public RasterUIComponent(RasterGraphicsWindow parent, SkinImage image) {
		this.parent = parent;
		this.image = image;
	}

	public RasterUIComponent(RasterGraphicsWindow parent, BufferedImage image) {
		this(parent, SkinImage.of(image));
	}

	public RasterUIComponent(RasterGraphicsWindow parent, SkinImage image, int x, int y) {
		this(parent, image);
		this.x = x;
		this.y = y;
	}

	public RasterUIComponent(RasterGraphicsWindow parent, BufferedImage image, int x, int y) {
		this(parent, SkinImage.of(image), x, y);
	}

	public BufferedImage getImage() {
		return image.get();
	}

	public int getX() {
		return x;
	}

	public void setX(int x) {
		this.x = x;
	}

	public int getY() {
		return y;
	}

	public void setY(int y) {
		this.y = y;
	}

	public int getWidth() {
		return image.getWidth();
	}

	public int getHeight() {
		return image.getHeight();
	}

	/**
	 * Wraps a skin-derived input image for this component: when the parent window has a
	 * {@link x.mvmn.sonivm.ui.retro.SkinAdjustmentService}, the image is registered with it —
	 * adjusted pixels are fetched at paint time and the owner repaints when the adjustment
	 * changes. Without a service the image is wrapped raw, preserving today's identity behavior.
	 */
	protected SkinImage registerSkinImage(BufferedImage raw) {
		SkinAdjustmentService service = parent != null ? parent.getAdjustmentService() : null;
		return service != null ? service.register(raw, this::repaint) : SkinImage.of(raw);
	}

	protected SkinImage[] registerSkinImages(BufferedImage[] raws) {
		SkinImage[] registered = new SkinImage[raws.length];
		for (int i = 0; i < raws.length; i++) {
			registered[i] = registerSkinImage(raws[i]);
		}
		return registered;
	}

	protected boolean inComponentRange(int parentX, int parentY) {
		int x = parent.originalScaleCoord(parentX);
		int y = parent.originalScaleCoord(parentY);
		return x >= this.getX() && x <= this.getX() + this.getWidth() && y >= this.getY() && y <= this.getY() + this.getHeight();
	}

	public void repaint() {
		parent.repaintChildComponent(this);
	}

	@Override
	public void mouseClicked(MouseEvent e) {
		if (e.getClickCount() == 2 && inComponentRange(e.getX(), e.getY())) {
			doubleClickListeners.forEach(Runnable::run);
		}
	}

	@Override
	public void mousePressed(MouseEvent e) {
		boolean wasPressed = this.pressed;
		if (inComponentRange(e.getX(), e.getY())) {
			this.pressed = true;
			this.mouseInRange = true;
		}
		if (this.pressed != wasPressed) {
			repaint();
		}
	}

	@Override
	public void mouseReleased(MouseEvent e) {
		boolean wasPressed = this.pressed;
		this.pressed = false;
		if (this.pressed != wasPressed) {
			if (this.mouseInRange) {
				onPressBeforeRepaint();
				repaint();
				onPressAfterRepaint();
			}
		}
	}

	protected void onPressBeforeRepaint() {}

	protected void onPressAfterRepaint() {
		listerens.forEach(Runnable::run);
	}

	@Override
	public void mouseEntered(MouseEvent e) {}

	@Override
	public void mouseExited(MouseEvent e) {}

	public MouseListener getMouseListener() {
		return this;
	}

	public MouseMotionListener getMouseMotionListener() {
		return this;
	}

	public void addListener(Runnable onClick) {
		listerens.add(onClick);
	}

	public void addDoubleClickListener(Runnable onDoubleClick) {
		doubleClickListeners.add(onDoubleClick);
	}

	@Override
	public void mouseDragged(MouseEvent e) {
		if (this.pressed) {
			boolean wasInRange = this.mouseInRange;
			this.mouseInRange = inComponentRange(e.getX(), e.getY());
			if (wasInRange != this.mouseInRange) {
				repaint();
			}
		}
	}

	@Override
	public void mouseMoved(MouseEvent e) {}

	public boolean isAutoScaled() {
		return false;
	}

	public void setScale(double scale) {}
}
