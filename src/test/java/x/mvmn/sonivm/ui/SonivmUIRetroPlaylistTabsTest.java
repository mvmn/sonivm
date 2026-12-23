package x.mvmn.sonivm.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

import javax.swing.JTabbedPane;

import org.junit.jupiter.api.Test;

import x.mvmn.sonivm.PlaybackController;
import x.mvmn.sonivm.WinAmpSkinsService;
import x.mvmn.sonivm.eq.EqualizerPresetService;
import x.mvmn.sonivm.eq.SonivmEqualizerService;
import x.mvmn.sonivm.lastfm.LastFMScrobblingService;
import x.mvmn.sonivm.playqueue.impl.PlaybackQueueServiceImpl;
import x.mvmn.sonivm.prefs.PreferencesService;
import x.mvmn.sonivm.ui.model.PlaybackQueueTableModel;
import x.mvmn.sonivm.ui.retro.RetroUIPlaylistWindow;
import x.mvmn.sonivm.util.Tuple3;

/**
 * Tab-sync tests for the retro playlist window: its queue tabs must mirror the queue service (count,
 * titles, viewed-queue selection) after (re)build and after runtime queue add/remove/rename, a rebuild
 * must not echo an intermediate selection back into the service, and a user tab selection must switch
 * the viewed queue. Headless: real {@link PlaybackQueueServiceImpl} and {@link JTabbedPane}, mocked
 * heavyweight collaborators (same construction pattern as {@link SonivmUISkinAdjustmentWiringTest}).
 */
class SonivmUIRetroPlaylistTabsTest {

	private final PlaybackQueueServiceImpl queueService = new PlaybackQueueServiceImpl();
	private final JTabbedPane tabs = new JTabbedPane();
	private final SonivmUI ui;

	SonivmUIRetroPlaylistTabsTest() {
		ui = new SonivmUI(mock(SonivmMainWindow.class), mock(EqualizerWindow.class), null,
				mock(SonivmTrayIconPopupMenu.class), mock(PreferencesService.class), mock(PlaybackController.class),
				mock(LastFMScrobblingService.class), queueService, mock(WinAmpSkinsService.class),
				mock(SonivmEqualizerService.class), mock(EqualizerPresetService.class),
				mock(PlaybackQueueTableModel.class));
		ui.retroUIWindows = Tuple3.of(null, null, RetroUIPlaylistWindow.builder().tabsPlaylists(tabs).build());
	}

	@Test
	void setupPopulatesTabsAndSelectsTheViewedQueue() {
		queueService.addQueue("Second");
		queueService.setCurrentlyViewedQueue(1);

		ui.setupRetroUIPlaylistTabs();

		assertEquals(2, tabs.getTabCount());
		assertEquals("Default", tabs.getTitleAt(0));
		assertEquals("Second", tabs.getTitleAt(1));
		assertEquals(1, tabs.getSelectedIndex());
		assertEquals(1, queueService.getCurrentlyViewedQueue());
	}

	@Test
	void userTabSelectionSwitchesTheViewedQueue() {
		queueService.addQueue("Second");

		ui.setupRetroUIPlaylistTabs();
		tabs.setSelectedIndex(1);

		assertEquals(1, queueService.getCurrentlyViewedQueue());
	}

	@Test
	void refreshTracksRuntimeQueueChangesWithoutClobberingTheViewedQueue() {
		ui.setupRetroUIPlaylistTabs();
		queueService.addQueue("Second");
		queueService.addQueue("Third");
		ui.refreshRetroUIPlaylistTabs(); // runtime adds keep the tabs in sync, as onQueueAdd does
		tabs.setSelectedIndex(1); // user picks queue 1 -> the listener switches the viewed queue
		assertEquals(1, queueService.getCurrentlyViewedQueue());

		queueService.setQueueName(2, "Renamed");
		ui.refreshRetroUIPlaylistTabs();

		assertEquals(3, tabs.getTabCount());
		assertEquals("Renamed", tabs.getTitleAt(2));
		assertEquals(1, tabs.getSelectedIndex()); // selection survives the rebuild
		assertEquals(1, queueService.getCurrentlyViewedQueue()); // rebuild events stay suppressed

		queueService.removeQueue(1); // the service shifts the viewed queue down to 0
		ui.refreshRetroUIPlaylistTabs();

		assertEquals(2, tabs.getTabCount());
		assertEquals("Renamed", tabs.getTitleAt(1)); // queue 1 ("Second") removed; the renamed queue shifts down
		assertEquals(0, tabs.getSelectedIndex());
		assertEquals(0, queueService.getCurrentlyViewedQueue());
	}
}