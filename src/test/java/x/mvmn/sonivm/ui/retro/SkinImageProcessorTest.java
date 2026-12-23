package x.mvmn.sonivm.ui.retro;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.image.BufferedImage;

import org.junit.jupiter.api.Test;

class SkinImageProcessorTest {

	private static BufferedImage imageOf(int width, int height, int... argbPixels) {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		image.setRGB(0, 0, width, height, argbPixels, 0, width);
		return image;
	}

	private static int[] pixelsOf(BufferedImage image) {
		return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
	}

	private static int channelsOf(int argb) {
		return (argb >> 16) & 0xFF;
	}

	private static int greenOf(int argb) {
		return (argb >> 8) & 0xFF;
	}

	private static int blueOf(int argb) {
		return argb & 0xFF;
	}

	private static int alphaOf(int argb) {
		return (argb >>> 24) & 0xFF;
	}

	@Test
	void identityIsPixelIdentical() {
		int[] pixels = { 0xFFFF0000, 0x8000FF00, 0x00123456, 0xFFFFFFFF, 0xFF804020, 0xFF000000 };
		BufferedImage source = imageOf(3, 2, pixels);
		BufferedImage result = SkinImageProcessor.adjust(source, ColorAdjustment.identity());
		assertEquals(BufferedImage.TYPE_INT_ARGB, result.getType());
		assertArrayEquals(pixels, pixelsOf(result));
	}

	@Test
	void identityDoesNotMutateSource() {
		BufferedImage source = imageOf(2, 2, 0xFFFF0000, 0x4000FF00, 0x000000FF, 0xFFFFFFFF);
		int[] before = pixelsOf(source);
		SkinImageProcessor.adjust(source, new ColorAdjustment(120, 50, -30, 80));
		assertArrayEquals(before, pixelsOf(source));
	}

	@Test
	void nonArgbSourceIsNormalizedToArgb() {
		BufferedImage source = new BufferedImage(2, 2, BufferedImage.TYPE_3BYTE_BGR);
		source.setRGB(0, 0, 2, 2, new int[] { 0xFFFF0000, 0xFF00FF00, 0xFF0000FF, 0xFFFFFFFF }, 0, 2);
		BufferedImage result = SkinImageProcessor.adjust(source, ColorAdjustment.identity());
		assertEquals(BufferedImage.TYPE_INT_ARGB, result.getType());
		assertArrayEquals(source.getRGB(0, 0, 2, 2, null, 0, 2), pixelsOf(result));
	}

	@Test
	void hueRotationRotatesKnownPixel() {
		BufferedImage red = imageOf(1, 1, 0xFFFF0000);
		int rotated = pixelsOf(SkinImageProcessor.adjust(red, new ColorAdjustment(120, 0, 0, 0)))[0];
		assertEquals(255, alphaOf(rotated));
		assertEquals(0, channelsOf(rotated), 2);
		assertEquals(255, greenOf(rotated), 2);
		assertEquals(0, blueOf(rotated), 2);

		int halfTurn = pixelsOf(SkinImageProcessor.adjust(red, new ColorAdjustment(180, 0, 0, 0)))[0];
		assertEquals(0, channelsOf(halfTurn), 2);
		assertEquals(255, greenOf(halfTurn), 2);
		assertEquals(255, blueOf(halfTurn), 2);

		int negative = pixelsOf(SkinImageProcessor.adjust(red, new ColorAdjustment(-120, 0, 0, 0)))[0];
		assertEquals(0, channelsOf(negative), 2);
		assertEquals(0, greenOf(negative), 2);
		assertEquals(255, blueOf(negative), 2);
	}

	@Test
	void saturationDecreaseDesaturatesTowardGray() {
		BufferedImage source = imageOf(1, 1, 0xFFC89696); // (200, 150, 150), partially saturated
		int result = pixelsOf(SkinImageProcessor.adjust(source, new ColorAdjustment(0, -100, 0, 0)))[0];
		// Gray at the original lightness (~175): all channels equal.
		assertTrue(Math.abs(channelsOf(result) - greenOf(result)) <= 2);
		assertTrue(Math.abs(greenOf(result) - blueOf(result)) <= 2);
		assertEquals(175, channelsOf(result), 3);
	}

	@Test
	void saturationDecreaseLeavesGrayUnchanged() {
		BufferedImage gray = imageOf(1, 1, 0xFF808080);
		int result = pixelsOf(SkinImageProcessor.adjust(gray, new ColorAdjustment(0, -100, 0, 0)))[0];
		assertEquals(128, channelsOf(result), 1);
		assertEquals(128, greenOf(result), 1);
		assertEquals(128, blueOf(result), 1);
	}

	@Test
	void lightnessMovesInDefinedDirection() {
		BufferedImage gray = imageOf(1, 1, 0xFF646464); // (100, 100, 100), l ~ 0.392
		int lighter = pixelsOf(SkinImageProcessor.adjust(gray, new ColorAdjustment(0, 0, 50, 0)))[0];
		assertEquals(228, channelsOf(lighter), 3);

		int darker = pixelsOf(SkinImageProcessor.adjust(gray, new ColorAdjustment(0, 0, -50, 0)))[0];
		assertEquals(0, channelsOf(darker), 1);

		BufferedImage colored = imageOf(1, 1, 0xFF643232); // (100, 50, 50)
		int coloredOriginal = pixelsOf(colored)[0];
		int coloredLighter = pixelsOf(SkinImageProcessor.adjust(colored, new ColorAdjustment(0, 0, 50, 0)))[0];
		assertTrue(channelsOf(coloredLighter) >= channelsOf(coloredOriginal));
		assertTrue(greenOf(coloredLighter) >= greenOf(coloredOriginal));
		assertTrue(blueOf(coloredLighter) >= blueOf(coloredOriginal));
	}

	@Test
	void contrastExpandsAroundMidGray() {
		BufferedImage source = imageOf(3, 1, 0xFFC8C8C8, 0xFF373737, 0xFF808080); // 200, 55, 128
		int[] result = pixelsOf(SkinImageProcessor.adjust(source, new ColorAdjustment(0, 0, 0, 100)));
		assertEquals(255, channelsOf(result[0]), 1);
		assertEquals(0, channelsOf(result[1]), 1);
		assertEquals(128, channelsOf(result[2]), 1); // midpoint invariant
	}

	@Test
	void contrastFlattensToMidGray() {
		BufferedImage source = imageOf(2, 1, 0xFFFF0000, 0xFF00FFFF);
		int[] result = pixelsOf(SkinImageProcessor.adjust(source, new ColorAdjustment(0, 0, 0, -100)));
		for (int pixel : result) {
			assertEquals(128, channelsOf(pixel));
			assertEquals(128, greenOf(pixel));
			assertEquals(128, blueOf(pixel));
			assertEquals(255, alphaOf(pixel));
		}
	}

	@Test
	void alphaIsPreserved() {
		BufferedImage partial = imageOf(1, 1, 0x80FF0000);
		int result = pixelsOf(SkinImageProcessor.adjust(partial, new ColorAdjustment(120, 0, 0, 50)))[0];
		assertEquals(0x80, alphaOf(result));
		assertEquals(0, channelsOf(result), 2); // still hue-rotated toward green
		assertEquals(255, greenOf(result), 2);

		BufferedImage transparent = imageOf(1, 1, 0x00123456);
		int transparentResult = pixelsOf(
				SkinImageProcessor.adjust(transparent, new ColorAdjustment(120, 50, 50, -50)))[0];
		assertEquals(0x00, alphaOf(transparentResult));
	}

	@Test
	void combinedParametersKeepAllAlphaBytes() {
		int[] pixels = { 0xFFFF0000, 0x8000FF00, 0x400000FF, 0x00000000, 0xFFFFFFFF, 0xFF123456 };
		BufferedImage source = imageOf(3, 2, pixels);
		int[] result = pixelsOf(SkinImageProcessor.adjust(source, new ColorAdjustment(90, 50, 20, -50)));
		for (int i = 0; i < pixels.length; i++) {
			assertEquals(alphaOf(pixels[i]), alphaOf(result[i]), "alpha of pixel " + i);
		}
	}

	@Test
	void adjustColorIdentityReturnsSameColor() {
		Color color = new Color(0x123456);
		assertSame(color, SkinImageProcessor.adjustColor(color, ColorAdjustment.identity()));
		assertSame(color, SkinImageProcessor.adjustColor(color, null));
	}

	@Test
	void adjustColorNullColorReturnsNull() {
		assertNull(SkinImageProcessor.adjustColor(null, new ColorAdjustment(30, 30, 30, 30)));
	}

	@Test
	void adjustColorMatchesImagePipeline() {
		ColorAdjustment adjustment = new ColorAdjustment(120, -40, 25, 60);
		int[] argbs = { 0xFFFF0000, 0x8000FF00, 0xFF123456, 0x40ABCDEF, 0xFF808080 };
		for (int argb : argbs) {
			Color color = new Color(argb, true);
			Color adjusted = SkinImageProcessor.adjustColor(color, adjustment);
			BufferedImage onePixel = imageOf(1, 1, argb);
			int pipelinePixel = pixelsOf(SkinImageProcessor.adjust(onePixel, adjustment))[0];
			assertEquals(pipelinePixel, adjusted.getRGB(),
					"adjustColor must match the image pipeline for 0x" + Integer.toHexString(argb));
		}
	}

	@Test
	void adjustColorRotatesHue() {
		Color red = new Color(0xFF0000);
		Color rotated = SkinImageProcessor.adjustColor(red, new ColorAdjustment(120, 0, 0, 0));
		assertEquals(0, rotated.getRed(), 2);
		assertEquals(255, rotated.getGreen(), 2);
		assertEquals(0, rotated.getBlue(), 2);
	}

	@Test
	void adjustColorPreservesAlpha() {
		Color partial = new Color(0x80FF0000, true);
		Color adjusted = SkinImageProcessor.adjustColor(partial, new ColorAdjustment(120, 0, 0, 50));
		assertEquals(0x80, adjusted.getAlpha());
		assertEquals(0, adjusted.getRed(), 2);
		assertEquals(255, adjusted.getGreen(), 2);
	}
}
