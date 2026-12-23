package x.mvmn.sonivm.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import x.mvmn.sonivm.PlaybackController;
import x.mvmn.sonivm.WinAmpSkinsService;
import x.mvmn.sonivm.eq.EqualizerPresetService;
import x.mvmn.sonivm.eq.SonivmEqualizerService;
import x.mvmn.sonivm.lastfm.LastFMScrobblingService;
import x.mvmn.sonivm.playqueue.PlaybackQueueService;
import x.mvmn.sonivm.prefs.PreferencesService;
import x.mvmn.sonivm.ui.model.PlaybackQueueTableModel;
import x.mvmn.sonivm.ui.retro.ColorAdjustment;

/**
 * Wiring tests for the skin color adjustment lifecycle in {@link SonivmUI}: the stored adjustment
 * must be restored into the service at construction (before any retro UI build), every service
 * change must be persisted to preferences, and a missing/null stored value must yield identity.
 */
class SonivmUISkinAdjustmentWiringTest {

	private SonivmUI newUi(PreferencesService preferencesService) {
		return new SonivmUI(mock(SonivmMainWindow.class), mock(EqualizerWindow.class), null,
				mock(SonivmTrayIconPopupMenu.class), preferencesService, mock(PlaybackController.class),
				mock(LastFMScrobblingService.class), mock(PlaybackQueueService.class), mock(WinAmpSkinsService.class),
				mock(SonivmEqualizerService.class), mock(EqualizerPresetService.class),
				mock(PlaybackQueueTableModel.class));
	}

	@Test
	void storedAdjustmentIsRestoredIntoTheService() {
		ColorAdjustment stored = new ColorAdjustment(30, -10, 5, 15);
		PreferencesService prefs = mock(PreferencesService.class);
		when(prefs.getSkinColorAdjustment()).thenReturn(stored);

		SonivmUI ui = newUi(prefs);

		assertEquals(stored, ui.skinAdjustmentService.current());
	}

	@Test
	void serviceChangesArePersistedToPreferences() {
		PreferencesService prefs = mock(PreferencesService.class);
		when(prefs.getSkinColorAdjustment()).thenReturn(ColorAdjustment.identity());

		SonivmUI ui = newUi(prefs);
		ColorAdjustment changed = new ColorAdjustment(-45, 20, 0, 10);
		ui.skinAdjustmentService.setColorAdjustment(changed);

		verify(prefs).setSkinColorAdjustment(changed);
	}

	@Test
	void missingStoredAdjustmentDefaultsToIdentity() {
		PreferencesService prefs = mock(PreferencesService.class);
		when(prefs.getSkinColorAdjustment()).thenReturn(null);

		SonivmUI ui = newUi(prefs);

		assertEquals(ColorAdjustment.identity(), ui.skinAdjustmentService.current());
	}
}
