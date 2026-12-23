package x.mvmn.sonivm.prefs.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.Map;
import java.util.prefs.Preferences;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import x.mvmn.sonivm.ui.retro.ColorAdjustment;

class PreferencesServiceImplColorAdjustmentTest {

	private static final String KEY = "skinColorAdjustment";

	private Map<String, String> store;
	private PreferencesServiceImpl service;

	@BeforeEach
	void setUp() throws Exception {
		store = new HashMap<>();
		Preferences prefs = mock(Preferences.class);
		when(prefs.get(anyString(), any())).thenAnswer(invocation -> store.getOrDefault(invocation.getArgument(0),
				invocation.getArgument(1)));
		doAnswer(invocation -> {
			store.put(invocation.getArgument(0), invocation.getArgument(1));
			return null;
		}).when(prefs).put(anyString(), anyString());
		service = new PreferencesServiceImpl() {
			@Override
			protected Preferences getPreferences() {
				return prefs;
			}
		};
	}

	@Test
	void roundTripPersistsAllFourValues() {
		ColorAdjustment adjustment = new ColorAdjustment(10, -20, 30, 40);
		service.setSkinColorAdjustment(adjustment);
		assertEquals(adjustment, service.getSkinColorAdjustment());
	}

	@Test
	void missingKeyDefaultsToIdentity() {
		assertTrue(service.getSkinColorAdjustment().isIdentity());
	}

	@Test
	void malformedKeyDefaultsToIdentity() {
		store.put(KEY, "not-a-number");
		assertTrue(service.getSkinColorAdjustment().isIdentity());
		store.put(KEY, "1,2,3");
		assertTrue(service.getSkinColorAdjustment().isIdentity());
	}

	@Test
	void storedValuesAreClampedToRange() {
		service.setSkinColorAdjustment(new ColorAdjustment(500, -500, 0, 0));
		ColorAdjustment stored = service.getSkinColorAdjustment();
		assertEquals(ColorAdjustment.HUE_MAX, stored.getHueShift());
		assertEquals(ColorAdjustment.SATURATION_MIN, stored.getSaturation());
	}

	@Test
	void nullSaveStoresIdentity() {
		service.setSkinColorAdjustment(null);
		assertTrue(service.getSkinColorAdjustment().isIdentity());
	}
}
