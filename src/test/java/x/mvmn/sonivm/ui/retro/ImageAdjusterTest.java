package x.mvmn.sonivm.ui.retro;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

class ImageAdjusterTest {

	private static BufferedImage redPixel() {
		BufferedImage image = new BufferedImage(2, 1, BufferedImage.TYPE_INT_ARGB);
		image.setRGB(0, 0, 2, 1, new int[] { 0xFFFF0000, 0x80FF0000 }, 0, 2);
		return image;
	}

	private static int[] pixelsOf(BufferedImage image) {
		return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
	}

	@Test
	void processedOutputReflectsParams() {
		BufferedImage source = redPixel();
		ColorAdjustment params = new ColorAdjustment(120, 0, 0, 0);
		ImageAdjuster adjuster = new ImageAdjuster(source, params);
		assertSame(source, adjuster.getSource());
		assertEquals(params, adjuster.getParams());
		int[] result = pixelsOf(adjuster.get());
		assertEquals(255, (result[0] >>> 24) & 0xFF);
		assertEquals(0, (result[0] >> 16) & 0xFF, 2); // rotated toward green
		assertEquals(255, (result[0] >> 8) & 0xFF, 2);
		assertEquals(0x80, (result[1] >>> 24) & 0xFF); // alpha preserved
	}

	@Test
	void identityOutputIsPixelIdenticalToSource() {
		BufferedImage source = redPixel();
		ImageAdjuster adjuster = new ImageAdjuster(source, ColorAdjustment.identity());
		BufferedImage result = adjuster.get();
		assertNotSame(source, result);
		assertArrayEquals(pixelsOf(source), pixelsOf(result));
	}

	@Test
	void nullInitialParamsBecomeIdentity() {
		ImageAdjuster adjuster = new ImageAdjuster(redPixel(), null);
		assertTrue(adjuster.getParams().isIdentity());
	}

	@Test
	void cacheIsReusedAcrossRepeatedGetsWithUnchangedParams() {
		ImageAdjuster adjuster = new ImageAdjuster(redPixel(), new ColorAdjustment(90, 0, 0, 0));
		BufferedImage first = adjuster.get();
		BufferedImage second = adjuster.get();
		assertSame(first, second);
	}

	@Test
	void setParamsRecomputesFromOriginalSourceWithoutCompounding() {
		BufferedImage source = redPixel();
		ImageAdjuster adjuster = new ImageAdjuster(source, ColorAdjustment.identity());
		BufferedImage identityResult = adjuster.get();

		adjuster.setParams(new ColorAdjustment(120, 0, 0, 0));
		BufferedImage hueResult = adjuster.get();
		assertNotSame(identityResult, hueResult);
		assertArrayEquals(pixelsOf(SkinImageProcessor.adjust(source, new ColorAdjustment(120, 0, 0, 0))),
				pixelsOf(hueResult));

		// A second change recomputes from the source again — never from the previous result.
		adjuster.setParams(new ColorAdjustment(60, 0, 0, 0));
		BufferedImage secondHueResult = adjuster.get();
		assertNotSame(hueResult, secondHueResult);
		assertArrayEquals(pixelsOf(SkinImageProcessor.adjust(source, new ColorAdjustment(60, 0, 0, 0))),
				pixelsOf(secondHueResult));
	}

	@Test
	void dimensionsMatchSource() {
		ImageAdjuster adjuster = new ImageAdjuster(redPixel(), ColorAdjustment.identity());
		assertEquals(2, adjuster.getWidth());
		assertEquals(1, adjuster.getHeight());
	}

	@Test
	void callbackFiresOnlyOnActualChange() {
		AtomicInteger callbackCount = new AtomicInteger();
		ImageAdjuster adjuster = new ImageAdjuster(redPixel(), ColorAdjustment.identity());
		adjuster.setOnChange(callbackCount::incrementAndGet);

		adjuster.setParams(ColorAdjustment.identity()); // equal — no fire
		assertEquals(0, callbackCount.get());

		adjuster.setParams(new ColorAdjustment(30, 0, 0, 0));
		assertEquals(1, callbackCount.get());

		adjuster.setParams(new ColorAdjustment(30, 0, 0, 0)); // equal — no fire
		assertEquals(1, callbackCount.get());

		adjuster.setParams(new ColorAdjustment(-30, 0, 0, 0));
		assertEquals(2, callbackCount.get());
	}

	@Test
	void sourceIsNeverMutated() {
		BufferedImage source = redPixel();
		int[] before = pixelsOf(source);
		ImageAdjuster adjuster = new ImageAdjuster(source, ColorAdjustment.identity());
		adjuster.get();
		adjuster.setParams(new ColorAdjustment(180, 100, -50, 100));
		adjuster.get();
		adjuster.setParams(ColorAdjustment.identity());
		adjuster.get();
		assertArrayEquals(before, pixelsOf(source));
	}
}
