package x.mvmn.sonivm.ui.retro;

import java.awt.Color;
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
			pixels[i] = (alpha << 24)
					| adjustRgb((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, hueDelta, saturationDelta, lightnessDelta,
							contrastLut);
		}
		result.setRGB(0, 0, width, height, pixels, 0, width);
		return result;
	}

	/**
	 * Applies the same {@link ColorAdjustment} pipeline as {@link #adjust(BufferedImage, ColorAdjustment)} to a
	 * single color, preserving its alpha. Used for the skin-derived text and background colors (sampled from the
	 * skin's font regions or read from the playlist INI) so they shift consistently with the skin imagery. The
	 * identity adjustment returns the input color unchanged.
	 */
	public static Color adjustColor(Color color, ColorAdjustment adjustment) {
		if (color == null) {
			return null;
		}
		ColorAdjustment effective = adjustment != null ? adjustment : ColorAdjustment.identity();
		if (effective.isIdentity()) {
			return color;
		}
		int argb = color.getRGB();
		int alpha = (argb >>> 24) & 0xFF;
		float hueDelta = effective.getHueShift() / 360.0f;
		float saturationDelta = effective.getSaturation() / 100.0f;
		float lightnessDelta = effective.getLightness() / 100.0f;
		int[] contrastLut = effective.getContrast() == 0 ? null : buildContrastLut(effective.getContrast());
		int rgb = adjustRgb((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, hueDelta, saturationDelta, lightnessDelta,
				contrastLut);
		return new Color((alpha << 24) | rgb, true);
	}

	private static int adjustRgb(int red8, int green8, int blue8, float hueDelta, float saturationDelta, float lightnessDelta,
			int[] contrastLut) {
		float r = red8 / 255.0f;
		float g = green8 / 255.0f;
		float b = blue8 / 255.0f;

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
		return (ri << 16) | (gi << 8) | bi;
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
