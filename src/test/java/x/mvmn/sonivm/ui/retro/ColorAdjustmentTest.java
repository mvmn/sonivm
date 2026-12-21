package x.mvmn.sonivm.ui.retro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ColorAdjustmentTest {

	@Test
	void identityIsAllZeroes() {
		ColorAdjustment identity = ColorAdjustment.identity();
		assertTrue(identity.isIdentity());
		assertEquals(0, identity.getHueShift());
		assertEquals(0, identity.getSaturation());
		assertEquals(0, identity.getLightness());
		assertEquals(0, identity.getContrast());
		assertEquals(new ColorAdjustment(0, 0, 0, 0), identity);
	}

	@Test
	void gettersReturnConstructedValues() {
		ColorAdjustment adjustment = new ColorAdjustment(45, -30, 60, -90);
		assertEquals(45, adjustment.getHueShift());
		assertEquals(-30, adjustment.getSaturation());
		assertEquals(60, adjustment.getLightness());
		assertEquals(-90, adjustment.getContrast());
		assertFalse(adjustment.isIdentity());
	}

	@Test
	void hueShiftClampsAtBothBounds() {
		assertEquals(ColorAdjustment.HUE_MAX, new ColorAdjustment(500, 0, 0, 0).getHueShift());
		assertEquals(ColorAdjustment.HUE_MIN, new ColorAdjustment(-500, 0, 0, 0).getHueShift());
		assertEquals(ColorAdjustment.HUE_MAX, new ColorAdjustment(ColorAdjustment.HUE_MAX, 0, 0, 0).getHueShift());
		assertEquals(ColorAdjustment.HUE_MIN, new ColorAdjustment(ColorAdjustment.HUE_MIN, 0, 0, 0).getHueShift());
	}

	@Test
	void saturationClampsAtBothBounds() {
		assertEquals(ColorAdjustment.SATURATION_MAX, new ColorAdjustment(0, 500, 0, 0).getSaturation());
		assertEquals(ColorAdjustment.SATURATION_MIN, new ColorAdjustment(0, -500, 0, 0).getSaturation());
	}

	@Test
	void lightnessClampsAtBothBounds() {
		assertEquals(ColorAdjustment.LIGHTNESS_MAX, new ColorAdjustment(0, 0, 500, 0).getLightness());
		assertEquals(ColorAdjustment.LIGHTNESS_MIN, new ColorAdjustment(0, 0, -500, 0).getLightness());
	}

	@Test
	void contrastClampsAtBothBounds() {
		assertEquals(ColorAdjustment.CONTRAST_MAX, new ColorAdjustment(0, 0, 0, 500).getContrast());
		assertEquals(ColorAdjustment.CONTRAST_MIN, new ColorAdjustment(0, 0, 0, -500).getContrast());
	}

	@Test
	void valueEqualityAndHashCode() {
		ColorAdjustment a = new ColorAdjustment(10, 20, 30, 40);
		ColorAdjustment b = new ColorAdjustment(10, 20, 30, 40);
		ColorAdjustment c = new ColorAdjustment(10, 20, 30, 41);
		assertEquals(a, b);
		assertEquals(a.hashCode(), b.hashCode());
		assertNotEquals(a, c);
		assertNotEquals(a, null);
		assertNotEquals(a, "not an adjustment");
		// Clamped values compare equal to their in-range counterparts.
		assertEquals(new ColorAdjustment(180, 0, 0, 0), new ColorAdjustment(1000, 0, 0, 0));
	}
}
