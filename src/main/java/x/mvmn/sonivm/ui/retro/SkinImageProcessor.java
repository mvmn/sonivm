package x.mvmn.sonivm.ui.retro;

import java.awt.image.BufferedImage;

/**
 * Pure pixel pipeline applying a {@link ColorAdjustment} to an image: normalize to
 * {@link BufferedImage#TYPE_INT_ARGB}, per-pixel RGB-&gt;HSL with hue rotation and additive
 * saturation/lightness deltas, HSL-&gt;RGB, then a per-channel contrast LUT. The alpha channel
 * passes through untouched, so transparency and partial-alpha edges survive any adjustment.
 * <p>
 * The identity adjustment takes a fast path (a normalized copy without the HSL round-trip) so
 * that default rendering is bit-identical to the source pixels.
 */
public final class SkinImageProcessor {

	private SkinImageProcessor() {
	}

	public static BufferedImage adjust(BufferedImage source, ColorAdjustment adjustment) {
		int width = source.getWidth();
		int height = source.getHeight();
		BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		int[] pixels = source.getRGB(0, 0, width, height, null, 0, width);
		if (adjustment.isIdentity()) {
			result.setRGB(0, 0, width, height, pixels, 0, width);
			return result;
		}
		float hueDelta = adjustment.getHueShift() / 360.0f;
		float saturationDelta = adjustment.getSaturation() / 100.0f;
		float lightnessDelta = adjustment.getLightness() / 100.0f;
		int[] contrastLut = adjustment.getContrast() == 0 ? null : buildContrastLut(adjustment.getContrast());
		for (int i = 0; i < pixels.length; i++) {
			int argb = pixels[i];
			int alpha = (argb >>> 24) & 0xFF;
			float r = ((argb >> 16) & 0xFF) / 255.0f;
			float g = ((argb >> 8) & 0xFF) / 255.0f;
			float b = (argb & 0xFF) / 255.0f;

			// RGB -> HSL
			float max = Math.max(r, Math.max(g, b));
			float min = Math.min(r, Math.min(g, b));
			float lightness = (max + min) / 2.0f;
			float hue = 0;
			float saturation = 0;
			if (max != min) {
				float delta = max - min;
				saturation = lightness > 0.5f ? delta / (2.0f - max - min) : delta / (max + min);
				if (max == r) {
					hue = (g - b) / delta + (g < b ? 6 : 0);
				} else if (max == g) {
					hue = (b - r) / delta + 2;
				} else {
					hue = (r - g) / delta + 4;
				}
				hue /= 6.0f;
			}

			// Adjust
			hue += hueDelta;
			hue -= Math.floor(hue);
			saturation = clamp01(saturation + saturationDelta);
			lightness = clamp01(lightness + lightnessDelta);

			// HSL -> RGB
			int ri;
			int gi;
			int bi;
			if (saturation == 0) {
				ri = gi = bi = to255(lightness);
			} else {
				float q = lightness < 0.5f ? lightness * (1 + saturation) : lightness + saturation - lightness * saturation;
				float p = 2 * lightness - q;
				ri = to255(hueToRgb(p, q, hue + 1.0f / 3.0f));
				gi = to255(hueToRgb(p, q, hue));
				bi = to255(hueToRgb(p, q, hue - 1.0f / 3.0f));
			}
			if (contrastLut != null) {
				ri = contrastLut[ri];
				gi = contrastLut[gi];
				bi = contrastLut[bi];
			}
			pixels[i] = (alpha << 24) | (ri << 16) | (gi << 8) | bi;
		}
		result.setRGB(0, 0, width, height, pixels, 0, width);
		return result;
	}

	private static float hueToRgb(float p, float q, float t) {
		if (t < 0) {
			t += 1;
		}
		if (t > 1) {
			t -= 1;
		}
		if (t < 1.0f / 6.0f) {
			return p + (q - p) * 6 * t;
		}
		if (t < 0.5f) {
			return q;
		}
		if (t < 2.0f / 3.0f) {
			return p + (q - p) * (2.0f / 3.0f - t) * 6;
		}
		return p;
	}

	private static int[] buildContrastLut(int contrast) {
		float factor = 1.0f + contrast / 100.0f; // [0, 2]
		int[] lut = new int[256];
		for (int v = 0; v < 256; v++) {
			float scaled = (v / 255.0f - 0.5f) * factor + 0.5f;
			lut[v] = to255(scaled);
		}
		return lut;
	}

	private static int to255(float value01) {
		return Math.round(clamp01(value01) * 255.0f);
	}

	private static float clamp01(float value) {
		return value < 0 ? 0 : (value > 1 ? 1 : value);
	}
}
