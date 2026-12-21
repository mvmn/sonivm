package x.mvmn.sonivm.ui.retro.rasterui;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import x.mvmn.sonivm.ui.retro.ColorAdjustment;
import x.mvmn.sonivm.ui.retro.ImageAdjuster;
import x.mvmn.sonivm.ui.retro.SkinAdjustmentService;
import x.mvmn.sonivm.ui.retro.SkinImage;
import x.mvmn.sonivm.ui.util.swing.ImageUtil;

/**
 * Headless seam tests for the retro UI color-adjustment integration. Components run against a
 * mocked parent window (real {@link RasterGraphicsWindow} construction is not headless-safe),
 * with a real {@link SkinAdjustmentService} behind it. They assert that skin inputs pass through
 * registered adjusters, that identity rendering is pixel-identical to raw rendering, and that
 * composite components recomposite from adjusted inputs when the service changes — in place,
 * without rebuilding anything.
 */
class RasterUiAdjustmentSeamTest {

	private SkinAdjustmentService service;
	private RasterGraphicsWindow parent;

	@BeforeEach
	void setUp() {
		service = new SkinAdjustmentService(ColorAdjustment.identity());
		parent = mock(RasterGraphicsWindow.class);
		when(parent.getAdjustmentService()).thenReturn(service);
	}

	private static BufferedImage solid(int argb) {
		BufferedImage image = new BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB);
		int[] pixels = new int[16];
		Arrays.fill(pixels, argb);
		image.setRGB(0, 0, 4, 4, pixels, 0, 4);
		return image;
	}

	private static int[] pixelsOf(BufferedImage image) {
		return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
	}

	private static void assertPixelNear(BufferedImage image, int x, int y, int red, int green, int blue) {
		int argb = image.getRGB(x, y);
		assertEquals(red, (argb >> 16) & 0xFF, 3);
		assertEquals(green, (argb >> 8) & 0xFF, 3);
		assertEquals(blue, argb & 0xFF, 3);
	}

	@Test
	void buttonIdentityRenderingIsPixelIdenticalToRawRendering() {
		BufferedImage released = solid(0xFFFF0000);
		BufferedImage pressed = solid(0xFF0000FF);
		RasterUIButton button = new RasterUIButton(parent, released, pressed, 0, 0);

		// Current (raw) rendering: the released state drawn onto the blank composite canvas.
		BufferedImage expected = new BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB);
		ImageUtil.drawOnto(expected, released, 0, 0);

		assertArrayEquals(pixelsOf(expected), pixelsOf(button.getImage()));
	}

	@Test
	void buttonServiceChangeRepaintsInPlaceAndUsesAdjustedInputs() {
		RasterUIButton button = new RasterUIButton(parent, solid(0xFFFF0000), solid(0xFF0000FF), 0, 0);
		assertEquals(2, service.getAdjusterCount()); // every state image holder is registered
		assertPixelNear(button.getImage(), 0, 0, 255, 0, 0); // identity: raw red

		service.setColorAdjustment(new ColorAdjustment(120, 0, 0, 0));

		assertPixelNear(button.getImage(), 0, 0, 0, 255, 0); // recomposited from the adjusted input
		// One repaint at construction plus one per registered state image (released + pressed) —
		// in production Swing's RepaintManager coalesces these region repaints. No rebuild involved.
		verify(parent, times(3)).repaintChildComponent(button);
	}

	@Test
	void toggleRecompositesFromAdjustedInputs() {
		RasterUIToggleButton toggle = new RasterUIToggleButton(parent, solid(0xFFFF0000), solid(0xFF0000FF), solid(0xFF00FF00),
				solid(0xFFFFFF00), 0, 0);
		assertEquals(4, service.getAdjusterCount()); // all four state images registered
		assertPixelNear(toggle.getImage(), 0, 0, 0, 255, 0); // off-released (green), buttonOn=false

		service.setColorAdjustment(new ColorAdjustment(120, 0, 0, 0));
		assertPixelNear(toggle.getImage(), 0, 0, 0, 0, 255); // green (120°) + 120° → blue

		toggle.setButtonOn(true);
		assertPixelNear(toggle.getImage(), 0, 0, 0, 255, 0); // on-released: red + 120° → green
	}

	@Test
	void windowBackgroundIdentityRenderingIsPixelIdenticalToRawRendering() {
		int width = 8;
		int height = 6;
		BufferedImage raw = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		int[] pixels = new int[width * height];
		Arrays.fill(pixels, 0xFFFF0000);
		pixels[0] = 0x00FF0000; // a transparent corner
		raw.setRGB(0, 0, width, height, pixels, 0, width);

		BufferedImage targetRaw = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D gRaw = targetRaw.createGraphics();
		RasterGraphicsWindow.paintBackgroundImage(gRaw, SkinImage.of(raw), width, width);
		gRaw.dispose();

		BufferedImage targetIdentity = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D gIdentity = targetIdentity.createGraphics();
		RasterGraphicsWindow.paintBackgroundImage(gIdentity, new ImageAdjuster(raw, ColorAdjustment.identity()), width, width);
		gIdentity.dispose();

		assertArrayEquals(pixelsOf(targetRaw), pixelsOf(targetIdentity));

		BufferedImage targetHue = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D gHue = targetHue.createGraphics();
		RasterGraphicsWindow.paintBackgroundImage(gHue, new ImageAdjuster(raw, new ColorAdjustment(120, 0, 0, 0)), width, width);
		gHue.dispose();

		assertFalse(Arrays.equals(pixelsOf(targetRaw), pixelsOf(targetHue)), "hue adjustment must change the background");
		assertPixelNear(targetHue, 4, 4, 0, 255, 0); // opaque red rotated to green
		assertEquals(0, (targetHue.getRGB(0, 0) >>> 24) & 0xFF); // transparent corner stays transparent
	}

	@Test
	void booleanIndicatorUsesAdjustedInputs() {
		RasterUIBooleanIndicator indicator = new RasterUIBooleanIndicator(parent, solid(0xFFFF0000), solid(0xFF00FF00), 0, 0);
		assertPixelNear(indicator.getImage(), 0, 0, 0, 255, 0); // identity inactive: green
		indicator.setActive(true);
		assertPixelNear(indicator.getImage(), 0, 0, 255, 0, 0); // identity active: red

		service.setColorAdjustment(new ColorAdjustment(120, 0, 0, 0));
		assertPixelNear(indicator.getImage(), 0, 0, 0, 255, 0); // adjusted active: red → green

		indicator.setActive(false);
		assertPixelNear(indicator.getImage(), 0, 0, 0, 0, 255); // adjusted inactive: green → blue
	}

	@Test
	void multiIndicatorUsesAdjustedInputs() {
		RasterUIMultiIndicator indicator = new RasterUIMultiIndicator(parent,
				new BufferedImage[] { solid(0xFFFF0000), solid(0xFF00FF00), solid(0xFF0000FF) }, 0, 0);
		assertPixelNear(indicator.getImage(), 0, 0, 255, 0, 0); // identity state 0: red

		service.setColorAdjustment(new ColorAdjustment(120, 0, 0, 0));
		assertPixelNear(indicator.getImage(), 0, 0, 0, 255, 0); // adjusted state 0: red → green

		indicator.setState(1);
		assertPixelNear(indicator.getImage(), 0, 0, 0, 0, 255); // adjusted state 1: green → blue
	}

	@Test
	void programmaticTextCanvasIsNotAdjustedOrRepainted() {
		// Non-skin imagery (programmatic text) must stay untouched by the adjustment.
		RasterUITextComponent textComponent = new RasterUITextComponent(parent, new Color(30, 30, 30), Color.WHITE, 40, 12, 0, 0, 0);
		textComponent.setText("track");
		textComponent.render();
		int[] before = pixelsOf(textComponent.getImage());

		service.setColorAdjustment(new ColorAdjustment(120, -50, 20, 30));

		assertEquals(0, service.getAdjusterCount()); // programmatic canvas never registers
		assertArrayEquals(before, pixelsOf(textComponent.getImage())); // untouched by the adjustment
	}

	@Test
	void sliderCompositesAdjustedBackground() {
		// Vertical slider, button parked at the bottom: pixel (0,0) shows the tiled background.
		RasterUISlider slider = new RasterUISlider(parent, solid(0xFFFF0000), solid(0xFF0000FF), solid(0xFF00FFFF), 0, 0, 10, 10,
				true);
		assertPixelNear(slider.getImage(), 0, 0, 255, 0, 0); // identity: raw red background tile

		service.setColorAdjustment(new ColorAdjustment(120, 0, 0, 0));
		assertPixelNear(slider.getImage(), 0, 0, 0, 255, 0); // recomposited from the adjusted background
	}

	@Test
	void extSliderCompositesAdjustedBackgrounds() {
		BufferedImage[] backgrounds = { solid(0xFFFF0000), solid(0xFF00FF00) };
		// Horizontal slider parked at x=6: pixel (2,0) shows background index 0.
		ExtRasterUISlider slider = new ExtRasterUISlider(parent, backgrounds, solid(0xFF0000FF), solid(0xFFFFFF00), 0, 0, 10, 6,
				false, position -> 0);
		assertPixelNear(slider.getImage(), 2, 0, 255, 0, 0); // identity: raw red background

		service.setColorAdjustment(new ColorAdjustment(120, 0, 0, 0));
		assertPixelNear(slider.getImage(), 2, 0, 0, 255, 0); // recomposited from the adjusted background
	}
}
