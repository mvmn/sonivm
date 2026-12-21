package x.mvmn.sonivm.ui.retro;

/**
 * Immutable color adjustment applied to skin-derived imagery: a hue rotation in degrees, additive
 * saturation and lightness deltas (in percent of the 0..1 HSL scale), and a contrast factor
 * (in percent, where 0 is neutral, +100 doubles the tonal range, -100 flattens to mid-gray).
 * All parameters are bounded; out-of-range values are clamped on construction. The all-zero
 * instance is the identity adjustment and renders pixel-identically to no adjustment at all.
 */
public final class ColorAdjustment {

	public static final int HUE_MIN = -180;
	public static final int HUE_MAX = 180;
	public static final int SATURATION_MIN = -100;
	public static final int SATURATION_MAX = 100;
	public static final int LIGHTNESS_MIN = -100;
	public static final int LIGHTNESS_MAX = 100;
	public static final int CONTRAST_MIN = -100;
	public static final int CONTRAST_MAX = 100;

	private static final ColorAdjustment IDENTITY = new ColorAdjustment(0, 0, 0, 0);

	private final int hueShift;
	private final int saturation;
	private final int lightness;
	private final int contrast;

	public ColorAdjustment(int hueShift, int saturation, int lightness, int contrast) {
		this.hueShift = clamp(hueShift, HUE_MIN, HUE_MAX);
		this.saturation = clamp(saturation, SATURATION_MIN, SATURATION_MAX);
		this.lightness = clamp(lightness, LIGHTNESS_MIN, LIGHTNESS_MAX);
		this.contrast = clamp(contrast, CONTRAST_MIN, CONTRAST_MAX);
	}

	public static ColorAdjustment identity() {
		return IDENTITY;
	}

	public boolean isIdentity() {
		return hueShift == 0 && saturation == 0 && lightness == 0 && contrast == 0;
	}

	public int getHueShift() {
		return hueShift;
	}

	public int getSaturation() {
		return saturation;
	}

	public int getLightness() {
		return lightness;
	}

	public int getContrast() {
		return contrast;
	}

	public static int clamp(int value, int min, int max) {
		return value < min ? min : (value > max ? max : value);
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof ColorAdjustment)) {
			return false;
		}
		ColorAdjustment that = (ColorAdjustment) o;
		return hueShift == that.hueShift && saturation == that.saturation && lightness == that.lightness
				&& contrast == that.contrast;
	}

	@Override
	public int hashCode() {
		int result = hueShift;
		result = 31 * result + saturation;
		result = 31 * result + lightness;
		result = 31 * result + contrast;
		return result;
	}

	@Override
	public String toString() {
		return "ColorAdjustment[hue=" + hueShift + ", saturation=" + saturation + ", lightness=" + lightness + ", contrast="
				+ contrast + "]";
	}
}
