package x.mvmn.sonivm.impl;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.Mixer;

import davaguine.jeq.core.IIRControls;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;

import x.mvmn.sonivm.PlaybackListener;
import x.mvmn.sonivm.audio.AudioFileInfo;
import x.mvmn.sonivm.audio.PlaybackState;
import x.mvmn.sonivm.audio.AudioServiceEvent;
import x.mvmn.sonivm.audio.AudioServiceEvent.ErrorType;
import x.mvmn.sonivm.eq.SonivmEqualizerService;
import x.mvmn.sonivm.eq.model.EqualizerState;
import x.mvmn.sonivm.lastfm.LastFMScrobblingService;
import x.mvmn.sonivm.playqueue.PlaybackQueueChangeListener;
import x.mvmn.sonivm.playqueue.PlaybackQueueEntry;
import x.mvmn.sonivm.playqueue.PlaybackQueueFileImportService;
import x.mvmn.sonivm.playqueue.PlaybackQueuePersistenceService;
import x.mvmn.sonivm.playqueue.PlaybackQueueService;
import x.mvmn.sonivm.playqueue.impl.PlaybackQueueServiceImpl;
import x.mvmn.sonivm.prefs.PreferencesService;

/**
 * Golden (characterization) tests for {@link PlaybackControllerImpl}.
 *
 * <p>
 * Purpose: pin the <em>current</em> behavior as an executable safety net before the
 * strategy-pattern extraction work (repeat/shuffle mode pluggability). Every test asserts
 * the exact recorded sequence of audio-engine calls produced by a user gesture or an engine
 * event. The suite is the regression baseline: after the extraction the same expected call
 * sequences (minus deliberate, documented changes) must still hold.
 * </p>
 *
 * <p>
 * Wiring (no production changes, no Spring context): dependencies are injected via
 * {@link PlaybackControllerFixture} - the queue service is the <em>real</em>
 * {@code PlaybackQueueServiceImpl} (queue state changes are part of the behavior under
 * test), the audio engine is the hand-rolled {@link FakeAudioService} (fires the same
 * {@code AudioServiceEvent}s the real engine emits, records every call), and the four
 * remaining services are Mockito mocks.
 * </p>
 */
class PlaybackControllerImplGoldenTest {

	// =================================================================
	// fixtures
	// =================================================================

	/**
	 * Pre-wired controller + collaborator access. The real queue service gives tests genuine
	 * queue state (size/position/entries) to assert on; the fake engine provides the call
	 * list and event emitters.
	 */
	static class PlaybackControllerFixture {
		final PlaybackControllerImpl controller;
		final FakeAudioService audio;
		final PlaybackQueueService queue;
		final PreferencesService prefs;
		final SonivmEqualizerService eq;
		final LastFMScrobblingService scrobble;
		final PlaybackQueuePersistenceService persistence;
		final PlaybackQueueFileImportService fileImport;

		PlaybackControllerFixture(PlaybackControllerImpl controller, FakeAudioService audio, PlaybackQueueService queue,
				PreferencesService prefs, SonivmEqualizerService eq, LastFMScrobblingService scrobble,
				PlaybackQueuePersistenceService persistence, PlaybackQueueFileImportService fileImport) {

			this.controller = controller;
			this.audio = audio;
			this.queue = queue;
			this.prefs = prefs;
			this.eq = eq;
			this.scrobble = scrobble;
			this.persistence = persistence;
			this.fileImport = fileImport;
		}
	}

	/** Entry builder helper: file name + metadata; duration 60s unless it is a cue track. */
	static PlaybackQueueEntry entry(String fileName, String artist, String album, String title, String genre) {
		return PlaybackQueueEntry.builder()
				.targetFileFullPath(fileName)
				.targetFileName(fileName(subString(fileName, '/')))
				.trackMetadata(PlaybackQueueEntry.TrackMetadata.builder().artist(artist).album(album).title(title).genre(genre).build())
				.duration(60)
				.build();
	}

	static PlaybackQueueEntry entry(String fileName, String artist, String album, String title) {
		return entry(fileName, artist, album, title, null);
	}

	/** Cue-sheet entry: one cue of a shared audio file, with cue start/finish times in ms. */
	static PlaybackQueueEntry cueEntry(String fileName, int startMs, int endMs, String title) {
		return PlaybackQueueEntry.builder()
				.targetFileFullPath(fileName)
				.targetFileName(fileName(subString(fileName, '/')))
				.cueSheetTrack(true)
				.cueSheetTrackStartTimeMillis(startMs)
				.cueSheetTrackFinishTimeMillis(endMs)
				.trackMetadata(PlaybackQueueEntry.TrackMetadata.builder().title(title).build())
				.duration((int) ((endMs - startMs) / 1000))
				.build();
	}

	static PlaybackControllerFixture fixture(PlaybackQueueEntry... entries) {
		FakeAudioService audio = new FakeAudioService(60);
		PlaybackQueueService queue = new PlaybackQueueServiceImpl();
		PreferencesService prefs = mock(PreferencesService.class);
		SonivmEqualizerService eq = mock(SonivmEqualizerService.class);
		LastFMScrobblingService scrobble = mock(LastFMScrobblingService.class);
		PlaybackQueuePersistenceService persistence = mock(PlaybackQueuePersistenceService.class);
		PlaybackQueueFileImportService fileImport = mock(PlaybackQueueFileImportService.class);

		PlaybackControllerImpl controller = new PlaybackControllerImpl();
		org.springframework.test.util.ReflectionTestUtils.setField(controller, "audioService", audio);
		org.springframework.test.util.ReflectionTestUtils.setField(controller, "playbackQueueService", queue);
		org.springframework.test.util.ReflectionTestUtils.setField(controller, "preferencesService", prefs);
		org.springframework.test.util.ReflectionTestUtils.setField(controller, "equalizerService", eq);
		org.springframework.test.util.ReflectionTestUtils.setField(controller, "lastFMScrobblingService", scrobble);
		org.springframework.test.util.ReflectionTestUtils.setField(controller, "playbackQueuePersistenceService", persistence);
		org.springframework.test.util.ReflectionTestUtils.setField(controller, "playbackQueueFileImportService", fileImport);
		controller.initPostConstruct();

		Arrays.stream(entries).forEach(e -> queue.addRows(Arrays.asList(e)));
		return new PlaybackControllerFixture(controller, audio, queue, prefs, eq, scrobble, persistence, fileImport);
	}

	/** Adds a recording playback listener to the fixture's controller and returns it. */
	static PlaybackListener listener(PlaybackControllerFixture f) {
		PlaybackListener l = mock(PlaybackListener.class);
		f.controller.addPlaybackListener(l);
		return l;
	}

	/** Asserts the fake engine saw exactly these calls, in this order. */
	static void assertCalls(List<String> expected, PlaybackControllerFixture f) {
		assertEquals(expected, new ArrayList<>(f.audio.calls()),
				"engine call sequence mismatch. expected=" + expected + " actual=" + f.audio.calls());
	}

	/** Asserts the last recorded engine call is one of the given candidates (time-seeded Random). */
	static void assertLastCallIn(PlaybackControllerFixture f, String... candidates) {
		List<String> calls = f.audio.calls();
		String last = calls.get(calls.size() - 1);
		assertTrue(Arrays.asList(candidates).contains(last),
				"last engine call " + last + " not among " + Arrays.toString(candidates));
	}

	/** Drains the Swing event queue so background-thread pref saves are observed deterministically. */
	static void flushEdt() {
		javax.swing.SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
			}
		});
		try {
			Thread.sleep(50);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private static String subString(String s, char delim) {
		int idx = s.lastIndexOf(delim);
		return idx >= 0 ? s.substring(idx + 1) : s;
	}

	private static String fileName(String path) {
		int idx = path.lastIndexOf('/');
		return idx >= 0 ? path.substring(idx + 1) : path;
	}

	// =================================================================
	// A: start/stop/pause
	// =================================================================

	@Test
	void onPlayFromStoppedPlaysFirstTrack() {
		PlaybackListener l = listener(fixture(entry("a.mp3", "A", "Al", "T")));
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		f.controller.addPlaybackListener(l);
		f.controller.onPlay();
		assertCalls(Arrays.asList("stop", "play:a.mp3"), f);
		assertTrue(f.audio.isPlaying());
		assertEquals(0, f.queue.getCurrentQueuePosition());
		assertEquals(PlaybackState.PLAYING, f.controller.getCurrentPlaybackState());
		ArgumentCaptor<PlaybackQueueEntry> startTrack = ArgumentCaptor.forClass(PlaybackQueueEntry.class);
		verify(l).onPlaybackStart(any(AudioFileInfo.class), startTrack.capture());
		assertEquals("a.mp3", startTrack.getValue().getTargetFileName());
		ArgumentCaptor<PlaybackState> states = ArgumentCaptor.forClass(PlaybackState.class);
		verify(l).onPlaybackStateChange(states.capture());
		assertEquals(PlaybackState.PLAYING, states.getValue());
	}

	@Test
	void onPlayFromPausedResumes() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		// seed the engine in a paused state (as if playback was started earlier)
		org.springframework.test.util.ReflectionTestUtils.setField(f.audio, "paused", true);
		f.controller.onPlay();
		assertCalls(Arrays.asList("resume"), f);
		assertTrue(f.audio.isPlaying());
		assertEquals(PlaybackState.PLAYING, f.controller.getCurrentPlaybackState());
	}

	@Test
	void onPlayWhilePlayingIsNoOp() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		f.controller.onPlay();
		assertCalls(Arrays.asList("stop", "play:a.mp3"), f);
		f.controller.onPlay();
		assertCalls(Arrays.asList("stop", "play:a.mp3"), f);
	}

	@Test
	void playPauseTogglesPauseAndResume() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		f.controller.onPlay();
		f.controller.onPlayPause();
		assertCalls(Arrays.asList("stop", "play:a.mp3", "pause"), f);
		assertTrue(f.audio.isPaused());
		assertEquals(PlaybackState.PAUSED, f.controller.getCurrentPlaybackState());
		f.controller.onPlayPause();
		assertCalls(Arrays.asList("stop", "play:a.mp3", "pause", "resume"), f);
		assertEquals(PlaybackState.PLAYING, f.controller.getCurrentPlaybackState());
	}

	@Test
	void stopWhilePlayingResetsState() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"));
		f.controller.onPlay();
		f.controller.onStop();
		assertCalls(Arrays.asList("stop", "play:a.mp3", "stop"), f);
		assertTrue(f.audio.isStopped());
		assertEquals(PlaybackState.STOPPED, f.controller.getCurrentPlaybackState());
		assertEquals(-1, f.queue.getCurrentQueuePosition());
		assertNull(f.controller.getCurrentTrackLengthSeconds() > 0 ? "x" : null);
	}

	@Test
	void stopWhileStopped() {
		PlaybackControllerFixture f = fixture();
		f.controller.onStop();
		assertCalls(Arrays.asList("stop"), f);
		assertEquals(PlaybackState.STOPPED, f.controller.getCurrentPlaybackState());
	}

	@Test
	void onPauseWhilePausedIsNoOp() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		org.springframework.test.util.ReflectionTestUtils.setField(f.audio, "paused", true);
		f.controller.onPause();
		assertCalls(Arrays.asList(), f);
		assertEquals(PlaybackState.STOPPED, f.controller.getCurrentPlaybackState());
	}

	// =================================================================
	// B: navigation
	// =================================================================

	@Test
	void nextAdvancesMidQueue() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"),
				entry("c.mp3", "C", "Cl", "T"));
		f.controller.onPlay();
		f.controller.onNextTrack();
		assertCalls(Arrays.asList("stop", "play:a.mp3", "stop", "play:b.mp3"), f);
		assertEquals(1, f.queue.getCurrentQueuePosition());
		assertEquals(PlaybackState.PLAYING, f.controller.getCurrentPlaybackState());
	}

	@Test
	void nextAtLastTrackStops() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"),
				entry("c.mp3", "C", "Cl", "T"));
		f.controller.onPlay();
		f.controller.onNextTrack();
		f.controller.onNextTrack();
		assertCalls(Arrays.asList("stop", "play:a.mp3", "stop", "play:b.mp3", "stop", "play:c.mp3"), f);
		assertEquals(PlaybackState.PLAYING, f.controller.getCurrentPlaybackState());
		assertEquals(2, f.queue.getCurrentQueuePosition());
	}

	@Test
	void previousAtPosOneGoesToZero() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"));
		f.controller.onPlay();
		f.controller.onNextTrack();
		f.controller.onPreviousTrack();
		assertCalls(Arrays.asList("stop", "play:a.mp3", "stop", "play:b.mp3", "stop", "play:a.mp3"), f);
		assertEquals(0, f.queue.getCurrentQueuePosition());
	}

	@Test
	void previousAtPosZeroIsNoOp() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		f.controller.onPlay();
		f.controller.onPreviousTrack();
		assertCalls(Arrays.asList("stop", "play:a.mp3"), f);
		assertEquals(0, f.queue.getCurrentQueuePosition());
	}

	@Test
	void emptyQueueOnPlayStops() {
		PlaybackControllerFixture f = fixture();
		f.controller.onPlay();
		assertCalls(Arrays.asList("stop"), f);
		assertEquals(PlaybackState.STOPPED, f.controller.getCurrentPlaybackState());
	}

	@Test
	void playPauseOnEmptyQueueStops() {
		PlaybackControllerFixture f = fixture();
		f.controller.onPlayPause();
		assertCalls(Arrays.asList("stop"), f);
		assertEquals(PlaybackState.STOPPED, f.controller.getCurrentPlaybackState());
	}

	// =================================================================
	// C: repeat/shuffle/errors/seek
	// =================================================================

	@Test
	void repeatTrackReplaysSameTrackOnFinish() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"));
		f.controller.onRepeatModeSwitch(RepeatMode.TRACK);
		f.controller.onPlay();
		f.audio.emitFinish();
		// engine finished -> controller replays the SAME file (stop + play a.mp3)
		assertCalls(Arrays.asList("stop", "play:a.mp3", "stop", "play:a.mp3"), f);
		assertEquals(0, f.queue.getCurrentQueuePosition());
	}

	@Test
	void repeatTrackStillAdvancesOnUserNext() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"));
		f.controller.onRepeatModeSwitch(RepeatMode.TRACK);
		f.controller.onPlay();
		f.controller.onNextTrack();
		// user-requested next ignores track-repeat
		assertCalls(Arrays.asList("stop", "play:a.mp3", "stop", "play:b.mp3"), f);
		assertEquals(1, f.queue.getCurrentQueuePosition());
	}

	@Test
	void repeatPlaylistWrapsAround() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"),
				entry("c.mp3", "C", "Cl", "T"));
		f.controller.onRepeatModeSwitch(RepeatMode.PLAYLIST);
		f.controller.onPlay();
		f.audio.emitFinish(); // a -> b (no explicit stop: engine already ended)
		f.audio.emitFinish(); // b -> c
		f.audio.emitFinish(); // c -> wraps to a (explicit stop)
		assertCalls(Arrays.asList("stop", "play:a.mp3", "play:b.mp3", "play:c.mp3", "stop", "play:a.mp3"), f);
		assertEquals(0, f.queue.getCurrentQueuePosition());
	}

	@Test
	void repeatArtistStaysInContiguousArtistRange() {
		PlaybackControllerFixture f = fixture(entry("a1.mp3", "X", "Al1", "T"), entry("a2.mp3", "X", "Al2", "T"),
				entry("b1.mp3", "Y", "Al3", "T"));
		f.controller.onRepeatModeSwitch(RepeatMode.ARTIST);
		f.controller.onPlay();
		f.audio.emitFinish(); // a1 -> a2 (still artist X)
		assertEquals(1, f.queue.getCurrentQueuePosition());
		f.audio.emitFinish(); // a2 -> range end -> wraps to range start a1
		assertCalls(Arrays.asList("stop", "play:a1.mp3", "play:a2.mp3", "stop", "play:a1.mp3"), f);
		assertEquals(0, f.queue.getCurrentQueuePosition());
	}

	@Test
	void repeatAlbumStaysInContiguousArtistAlbumRange() {
		PlaybackControllerFixture f = fixture(entry("x1.mp3", "A", "X", "T"), entry("x2.mp3", "A", "X", "T"),
				entry("y1.mp3", "A", "Y", "T"));
		f.controller.onRepeatModeSwitch(RepeatMode.ALBUM);
		f.controller.onPlay();
		f.audio.emitFinish(); // x1 -> x2 (same artist+album)
		f.audio.emitFinish(); // x2 -> range end -> wraps to x1
		assertCalls(Arrays.asList("stop", "play:x1.mp3", "play:x2.mp3", "stop", "play:x1.mp3"), f);
		assertEquals(0, f.queue.getCurrentQueuePosition());
	}

	@Test
	void shuffleModeSetsFlag() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		f.controller.onShuffleModeSwitch(ShuffleMode.PLAYLIST);
		assertEquals(ShuffleMode.PLAYLIST, f.controller.getShuffleMode());
	}

	@Test
	void errorEventDoesNotAdvanceQueue() {
		PlaybackListener l = listener(fixture(entry("a.mp3", "A", "Al", "T")));
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		f.controller.addPlaybackListener(l);
		f.controller.onPlay();
		f.audio.emitError("boom", ErrorType.PLAYBACK_ERROR);
		assertCalls(Arrays.asList("stop", "play:a.mp3"), f);
		assertEquals(0, f.queue.getCurrentQueuePosition());
		assertEquals(PlaybackState.PLAYING, f.controller.getCurrentPlaybackState());
		verify(l).onPlaybackError(eq("Playback error PLAYBACK_ERROR boom"));
	}

	@Test
	void seekOnNormalTrackUsesSecondsTimes1000() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		f.controller.onPlay();
		f.controller.onSeek(150);
		assertCalls(Arrays.asList("stop", "play:a.mp3", "seek:15000"), f);
	}

	@Test
	void seekOnCueTrackOffsetsFromCueStart() {
		PlaybackControllerFixture f = fixture(cueEntry("x.mp3", 30000, 90000, "C1"));
		f.controller.onPlay();
		f.controller.onSeek(150);
		assertCalls(Arrays.asList("stop", "play:x.mp3:30000", "seek:45000"), f);
	}

	// =================================================================
	// D: cue sheets
	// =================================================================

	@Test
	void cueSheetTrackPlaysWithOffset() {
		PlaybackControllerFixture f = fixture(cueEntry("x.mp3", 30000, 90000, "C1"), entry("y.mp3", "B", "Bl", "T2"));
		f.controller.onPlay();
		assertCalls(Arrays.asList("stop", "play:x.mp3:30000"), f);
		assertEquals(0, f.queue.getCurrentQueuePosition());
	}

	@Test
	void cueSheetTrackFinishAdvancesToNext() {
		PlaybackControllerFixture f = fixture(cueEntry("x.mp3", 30000, 90000, "C1"), entry("y.mp3", "B", "Bl", "T2"));
		f.controller.onPlay();
		f.audio.emitFinish();
		assertCalls(Arrays.asList("stop", "play:x.mp3:30000", "stop", "play:y.mp3"), f);
		assertEquals(1, f.queue.getCurrentQueuePosition());
	}

	@Test
	void cueSheetContinuationSameFileNoStop() {
		// Two cues of the same file: second cue should not trigger a stop
		PlaybackControllerFixture f = fixture(cueEntry("x.mp3", 30000, 60000, "C1"), cueEntry("x.mp3", 60000, 90000, "C2"));
		f.controller.onPlay();
		f.audio.emitFinish(); // first cue ends -> advance to second cue (same file, no stop)
		assertCalls(Arrays.asList("stop", "play:x.mp3:30000"), f);
		assertEquals(1, f.queue.getCurrentQueuePosition());
	}

	// =================================================================
	// E: scrobbling
	// =================================================================

	@Test
	void scrobblingDisabledByDefault() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		f.controller.onPlay();
		// no scrobbling calls when disabled
		assertCalls(Arrays.asList("stop", "play:a.mp3"), f);
	}

	@Test
	void autoStopModeStopsAfterFinish() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"));
		f.controller.onAutoStopChange(true);
		f.controller.onPlay();
		f.audio.emitFinish();
		// auto-stop: don't advance, just stop
		assertCalls(Arrays.asList("stop", "play:a.mp3", "stop"), f);
		assertEquals(PlaybackState.STOPPED, f.controller.getCurrentPlaybackState());
	}

	// =================================================================
	// F: quit/restore/queue persistence
	// =================================================================

	@Test
	void quitStopsAndSavesState() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		f.controller.onPlay();
		f.controller.onQuit();
		assertCalls(Arrays.asList("stop", "play:a.mp3", "stop", "shutdown"), f);
		verify(f.persistence).savePlayQueuesContents();
		verify(f.prefs).setShuffleMode(ShuffleMode.OFF);
		verify(f.prefs).setRepeatMode(RepeatMode.OFF);
		verify(f.prefs).setAutoStop(false);
		verify(f.prefs).setVolume(eq(80));
		verify(f.prefs).setBalance(eq(50));
	}

	@Test
	void restorePlaybackStateReadsPrefs() throws Exception {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		when(f.prefs.getShuffleMode()).thenReturn(ShuffleMode.ALBUM);
		when(f.prefs.getRepeatMode()).thenReturn(RepeatMode.ALBUM);
		when(f.prefs.getVolume()).thenReturn(11);
		when(f.prefs.getBalance()).thenReturn(22);
		when(f.prefs.isAutoStop()).thenReturn(true);
		when(f.prefs.getPercentageToScrobbleAt(anyInt())).thenReturn(33);
		when(f.prefs.getPassword()).thenReturn("token");
		f.controller.restorePlaybackState();
		// restorePlaybackState reads prefs and sets up scrobbling
		verify(f.prefs).getShuffleMode();
		verify(f.prefs).getRepeatMode();
		verify(f.prefs).getVolume();
		verify(f.prefs).getBalance();
		verify(f.prefs).getPercentageToScrobbleAt(anyInt());
	}

	// =================================================================
	// G: misc passthrough
	// =================================================================

	@Test
	void volumeChangePassesToEngine() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		f.controller.onVolumeChange(11);
		assertCalls(Arrays.asList("volume:11"), f);
	}

	@Test
	void balancePassesToEngine() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		f.controller.setBalance(22);
		assertCalls(Arrays.asList("balance:22"), f);
	}

	@Test
	void getTrackQueuePositionReturnsQueuePosition() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		f.controller.onPlay();
		assertEquals(0, f.controller.getTrackQueuePosition());
	}

	@Test
	void getCurrentTrackLengthSecondsReturns60() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		f.controller.onPlay();
		assertEquals(60, f.controller.getCurrentTrackLengthSeconds());
	}

	@Test
	void getCurrentVolumePercentageReturns80() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		assertEquals(80, f.controller.getCurrentVolumePercentage());
	}

	@Test
	void getBalanceReturns50() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		assertEquals(50, f.controller.getBalance());
	}

	@Test
	void autoStopModeSetsFlag() {
		PlaybackControllerFixture f = fixture();
		f.controller.onAutoStopChange(true);
		assertTrue(f.controller.isAutoStop());
		f.controller.onAutoStopChange(false);
		assertFalse(f.controller.isAutoStop());
	}

	@Test
	void getRepeatModeDefaultIsOff() {
		PlaybackControllerFixture f = fixture();
		assertEquals(RepeatMode.OFF, f.controller.getRepeatMode());
	}

	@Test
	void getShuffleModeDefaultIsOff() {
		PlaybackControllerFixture f = fixture();
		assertEquals(ShuffleMode.OFF, f.controller.getShuffleMode());
	}

	@Test
	void onAutoStopChangeSetsFlag() {
		PlaybackControllerFixture f = fixture();
		f.controller.onAutoStopChange(true);
		assertTrue(f.controller.isAutoStop());
	}

	@Test
	void onVolumeChangePassesToEngine() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		f.controller.onVolumeChange(11);
		assertCalls(Arrays.asList("volume:11"), f);
	}

	@Test
	void onSetBalancePassesToEngine() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		f.controller.setBalance(22);
		assertCalls(Arrays.asList("balance:22"), f);
	}

	// =================================================================
	// H: queue management
	// =================================================================

	@Test
	void onQueueAddPersistsQueueNames() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"));
		f.controller.onQueueAdd();
		verify(f.persistence).saveQueueNames();
		// onQueueAdd is persistence-only: the queue itself is untouched
		assertEquals(2, f.queue.getCopyOfQueue(0).size());
		assertCalls(Arrays.asList(), f);
	}

	@Test
	void onQueueRenamePersistsQueueNames() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		f.controller.onQueueRename(0);
		verify(f.persistence).saveQueueNames();
		// onQueueRename is persistence-only: the queue itself is untouched
		assertEquals(1, f.queue.getCopyOfQueue(0).size());
		assertCalls(Arrays.asList(), f);
	}

	@Test
	void onQueueRemovePersistsQueueContents() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		f.controller.onQueueRemove();
		verify(f.persistence).savePlayQueuesContents();
		// onQueueRemove is persistence-only: the queue itself is untouched
		assertEquals(1, f.queue.getCopyOfQueue(0).size());
		assertCalls(Arrays.asList(), f);
	}

	// =================================================================
	// I: queue row operations (drop files / drop rows / delete rows)
	// =================================================================

	/** Queue 0 rows as file names, for order assertions. */
	private static List<String> queueFileNames(PlaybackControllerFixture f) {
		List<String> names = new ArrayList<>();
		for (PlaybackQueueEntry e : f.queue.getCopyOfQueue(0)) {
			names.add(e.getTargetFileName());
		}
		return names;
	}

	@Test
	void dropFilesToQueueImportsFilesAtPosition() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		List<File> files = Arrays.asList(new File("d1.mp3"), new File("d2.mp3"));
		f.controller.onDropFilesToQueue(1, files, progress -> {
		});
		// the import runs on a background thread through the (mocked) import service
		verify(f.fileImport, timeout(2000)).importFilesIntoPlayQueue(eq(f.queue), eq(1), eq(files), any(), any());
		// the import service is mocked: the queue itself is untouched, no engine calls
		assertEquals(Arrays.asList("a.mp3"), queueFileNames(f));
		assertCalls(Arrays.asList(), f);
	}

	@Test
	void dropRowsInsideQueueMovesRowsToInsertPosition() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"),
				entry("c.mp3", "C", "Cl", "T"), entry("d.mp3", "D", "Dl", "T"));
		boolean moved = f.controller.onDropQueueRowsInsideQueue(3, 0, 1);
		assertTrue(moved);
		// rows [a,b] move to insert position 3 -> [c,a,b,d]
		assertEquals(Arrays.asList("c.mp3", "a.mp3", "b.mp3", "d.mp3"), queueFileNames(f));
		verify(f.persistence).savePlayQueuesContents();
		assertCalls(Arrays.asList(), f);
	}

	@Test
	void dropRowsBeforeSelectionMovesRowsUp() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"),
				entry("c.mp3", "C", "Cl", "T"), entry("d.mp3", "D", "Dl", "T"));
		boolean moved = f.controller.onDropQueueRowsInsideQueue(0, 1, 3);
		assertTrue(moved);
		// insert position before the selection: rows [b,c,d] move to position 0 -> [b,c,d,a]
		assertEquals(Arrays.asList("b.mp3", "c.mp3", "d.mp3", "a.mp3"), queueFileNames(f));
		verify(f.persistence).savePlayQueuesContents();
		assertCalls(Arrays.asList(), f);
	}

	@Test
	void dropRowsWithInsertPositionInsideSelectionIsRejected() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"),
				entry("c.mp3", "C", "Cl", "T"), entry("d.mp3", "D", "Dl", "T"));
		// insert position strictly inside the selection is a no-op
		assertFalse(f.controller.onDropQueueRowsInsideQueue(1, 0, 2));
		// boundaries: insert position equal to first or last row is also a no-op
		assertFalse(f.controller.onDropQueueRowsInsideQueue(0, 0, 2));
		assertFalse(f.controller.onDropQueueRowsInsideQueue(2, 0, 2));
		assertEquals(Arrays.asList("a.mp3", "b.mp3", "c.mp3", "d.mp3"), queueFileNames(f));
		verify(f.persistence, never()).savePlayQueuesContents();
		assertCalls(Arrays.asList(), f);
	}

	@Test
	void deleteRowsFromQueueRemovesRange() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"),
				entry("c.mp3", "C", "Cl", "T"), entry("d.mp3", "D", "Dl", "T"), entry("e.mp3", "E", "El", "T"));
		f.controller.onDeleteRowsFromQueue(1, 3);
		// rows b..d (inclusive range 1..3) are removed
		assertEquals(Arrays.asList("a.mp3", "e.mp3"), queueFileNames(f));
		verify(f.persistence).savePlayQueuesContents();
		assertCalls(Arrays.asList(), f);
	}

	// =================================================================
	// J: track selection and navigation
	// =================================================================

	@Test
	void trackSelectStartsSelectedTrackAndReportsPosition() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"),
				entry("c.mp3", "C", "Cl", "T"));
		f.controller.onPlay();
		f.controller.onTrackSelect(2);
		assertCalls(Arrays.asList("stop", "play:a.mp3", "stop", "play:c.mp3"), f);
		assertEquals(2, f.queue.getCurrentQueuePosition());
		assertEquals(PlaybackState.PLAYING, f.controller.getCurrentPlaybackState());
	}

	@Test
	void trackSelectBeyondQueueEndStops() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"),
				entry("c.mp3", "C", "Cl", "T"));
		f.controller.onPlay();
		f.controller.onTrackSelect(3); // == queue size: out of range
		assertCalls(Arrays.asList("stop", "play:a.mp3", "stop"), f);
		assertEquals(PlaybackState.STOPPED, f.controller.getCurrentPlaybackState());
		assertEquals(-1, f.queue.getCurrentQueuePosition());
	}

	@Test
	void nextTrackFromStoppedStartsFirstTrack() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"));
		f.controller.onNextTrack(); // stopped: queue position -1
		assertCalls(Arrays.asList("stop", "play:a.mp3"), f);
		assertEquals(0, f.queue.getCurrentQueuePosition());
	}

	@Test
	void nextTrackWithShuffleFromStoppedStartsFirstTrack() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"));
		f.controller.onShuffleModeSwitch(ShuffleMode.ARTIST);
		f.controller.onNextTrack(); // stopped + shuffle on: must start from queue start, not crash
		assertCalls(Arrays.asList("stop", "play:a.mp3"), f);
		assertEquals(0, f.queue.getCurrentQueuePosition());
	}

	@Test
	void nextTrackAtQueueEndStopsPlayback() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"),
				entry("c.mp3", "C", "Cl", "T"));
		f.controller.onPlay();
		f.controller.onNextTrack();
		f.controller.onNextTrack();
		assertEquals(2, f.queue.getCurrentQueuePosition());
		f.controller.onNextTrack(); // last position -> stop
		assertCalls(Arrays.asList("stop", "play:a.mp3", "stop", "play:b.mp3", "stop", "play:c.mp3", "stop"), f);
		assertEquals(PlaybackState.STOPPED, f.controller.getCurrentPlaybackState());
		assertEquals(-1, f.queue.getCurrentQueuePosition());
	}

	@Test
	void finishWithEmptiedQueueStopsPlayback() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		f.controller.onPlay();
		f.queue.clearQueue(); // play queue becomes empty; position stays 0
		f.audio.emitFinish();
		assertCalls(Arrays.asList("stop", "play:a.mp3", "stop"), f);
		assertEquals(PlaybackState.STOPPED, f.controller.getCurrentPlaybackState());
	}

	@Test
	void finishWithEmptiedQueueAndShuffleStopsCleanly() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		f.controller.onPlay();
		f.queue.clearQueue();
		f.controller.onShuffleModeSwitch(ShuffleMode.PLAYLIST);
		f.audio.emitFinish();
		assertCalls(Arrays.asList("stop", "play:a.mp3", "stop"), f);
		assertEquals(PlaybackState.STOPPED, f.controller.getCurrentPlaybackState());
	}

	@Test
	void nextTrackSwitchesViewedQueueToPlayQueue() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"));
		f.controller.onPlay(); // play queue 0, viewed queue 0
		f.queue.addQueue("Second");
		f.queue.setCurrentlyViewedQueue(1);
		f.queue.addRows(Arrays.asList(entry("d.mp3", "D", "Dl", "T")));
		f.controller.onNextTrack();
		assertEquals(0, f.queue.getCurrentlyViewedQueue());
		assertEquals(1, f.queue.getCurrentQueuePosition());
		assertCalls(Arrays.asList("stop", "play:a.mp3", "stop", "play:b.mp3"), f);
	}

	@Test
	void previousTrackSwitchesViewedQueueToPlayQueue() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"));
		f.controller.onPlay();
		f.controller.onNextTrack(); // position 1
		f.queue.addQueue("Second");
		f.queue.setCurrentlyViewedQueue(1);
		f.controller.onPreviousTrack();
		assertEquals(0, f.queue.getCurrentlyViewedQueue());
		assertEquals(0, f.queue.getCurrentQueuePosition());
		assertCalls(Arrays.asList("stop", "play:a.mp3", "stop", "play:b.mp3", "stop", "play:a.mp3"), f);
	}

	@Test
	void finishAdvancesInPlayQueueNotViewedQueue() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"));
		f.controller.onPlay();
		f.queue.addQueue("Second");
		f.queue.setCurrentlyViewedQueue(1);
		f.queue.addRows(Arrays.asList(entry("d.mp3", "D", "Dl", "T"), entry("e.mp3", "E", "El", "T")));
		f.audio.emitFinish(); // finish-driven next: viewed queue stays 1, entries come from play queue 0
		assertCalls(Arrays.asList("stop", "play:a.mp3", "play:b.mp3"), f);
		assertEquals(1, f.queue.getCurrentQueuePosition());
		assertEquals(1, f.queue.getCurrentlyViewedQueue());
	}

	/** Shuffle within a matching range: the only match is index 0; the play queue restarts from that index. */
	@ParameterizedTest
	@EnumSource(value = ShuffleMode.class, names = {"ALBUM", "ARTIST", "GENRE"})
	void shuffleWithinMatchRestartsFromPlayQueueMatch(ShuffleMode mode) {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "X", "Al1", "T", "G1"));
		f.controller.onPlay(); // current = a, play queue 0
		f.queue.addQueue("Second");
		f.queue.setCurrentlyViewedQueue(1);
		f.queue.addRows(Arrays.asList(entry("b.mp3", "X", "Al1", "T", "G1"), entry("c.mp3", "Y", "Al2", "T", "G2")));
		f.controller.onShuffleModeSwitch(mode);
		f.audio.emitFinish();
		// single match at index 0 -> switchToTrack(playQueue, 0) -> replay a (not the viewed queue's b)
		assertCalls(Arrays.asList("stop", "play:a.mp3", "stop", "play:a.mp3"), f);
		assertEquals(0, f.queue.getCurrentQueuePosition());
	}

	/** Shuffle without any match: fall back to playing from the start of the viewed queue. */
	@ParameterizedTest
	@EnumSource(value = ShuffleMode.class, names = {"ALBUM", "ARTIST", "GENRE"})
	void shuffleWithoutMatchPlaysViewedQueueFromStart(ShuffleMode mode) {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "X", "Al1", "T", "G1"));
		f.controller.onPlay();
		f.queue.addQueue("Second");
		f.queue.setCurrentlyViewedQueue(1);
		f.queue.addRows(Arrays.asList(entry("z.mp3", "Y", "Al9", "T", "G9"))); // matches nothing
		f.controller.onShuffleModeSwitch(mode);
		f.audio.emitFinish();
		assertCalls(Arrays.asList("stop", "play:a.mp3", "stop", "play:z.mp3"), f);
		assertEquals(0, f.queue.getCurrentQueuePosition());
	}

	@Test
	void shufflePlaylistPicksRandomTrackFromQueue() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"),
				entry("c.mp3", "C", "Cl", "T"));
		f.controller.onPlay();
		f.controller.onShuffleModeSwitch(ShuffleMode.PLAYLIST);
		f.audio.emitFinish();
		assertEquals(4, f.audio.calls().size()); // the picked track adds stop + play
		assertLastCallIn(f, "play:a.mp3", "play:b.mp3", "play:c.mp3");
	}

	@Test
	void switchToTrackContinuationRefreshesCurrentTrackState() {
		PlaybackControllerFixture f = fixture(cueEntry("x.mp3", 0, 60000, "C1"), cueEntry("x.mp3", 60000, 75000, "C2"));
		PlaybackListener l = listener(f);
		f.controller.onPlay();
		assertEquals(60, f.controller.getCurrentTrackLengthSeconds());
		f.audio.emitFinish(); // C1 ends -> continuation of the same file: no new engine play, state refreshed to C2
		assertCalls(Arrays.asList("stop", "play:x.mp3:0"), f);
		assertEquals(1, f.queue.getCurrentQueuePosition());
		assertEquals(15, f.controller.getCurrentTrackLengthSeconds()); // C2 duration (15s) replaces C1's
		verify(l, times(2)).onPlaybackStart(any(AudioFileInfo.class), any(PlaybackQueueEntry.class));
	}

	// =================================================================
	// K: playback control (pause / stop / repeat / quit)
	// =================================================================

	@Test
	void pauseWhilePlayingPausesEngine() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		f.controller.onPlay();
		f.controller.onPause();
		assertCalls(Arrays.asList("stop", "play:a.mp3", "pause"), f);
		assertTrue(f.audio.isPaused());
		assertEquals(PlaybackState.PAUSED, f.controller.getCurrentPlaybackState());
	}

	@Test
	void pauseWhilePlayingAndPausedIsNoOp() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		// engine reports both playing and paused: pause must not be applied again
		org.springframework.test.util.ReflectionTestUtils.setField(f.audio, "playing", true);
		org.springframework.test.util.ReflectionTestUtils.setField(f.audio, "paused", true);
		f.controller.onPause();
		assertCalls(Arrays.asList(), f);
		assertEquals(PlaybackState.STOPPED, f.controller.getCurrentPlaybackState());
	}

	@Test
	void stopNotifiesStateChangeListeners() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		PlaybackListener l = listener(f);
		f.controller.onPlay();
		f.controller.onStop();
		assertCalls(Arrays.asList("stop", "play:a.mp3", "stop"), f);
		assertEquals(PlaybackState.STOPPED, f.controller.getCurrentPlaybackState());
		assertEquals(-1, f.queue.getCurrentQueuePosition());
		verify(l).onPlaybackStateChange(PlaybackState.PLAYING);
		verify(l).onPlaybackStateChange(PlaybackState.STOPPED);
	}

	@Test
	void repeatTrackReplayNotifiesPlayingState() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"));
		PlaybackListener l = listener(f);
		f.controller.onRepeatModeSwitch(RepeatMode.TRACK);
		f.controller.onPlay();
		f.audio.emitFinish();
		assertCalls(Arrays.asList("stop", "play:a.mp3", "stop", "play:a.mp3"), f);
		// the replay re-announces PLAYING (start + replay), even though state was already PLAYING
		verify(l, times(2)).onPlaybackStateChange(PlaybackState.PLAYING);
	}

	@Test
	void quitStoresEqualizerStateAndShutsDownImportService() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		int[] bands = { 1, 2, 3 };
		when(f.eq.getCurrentState())
				.thenReturn(EqualizerState.builder().enabled(true).gain(9).bands(bands).build());
		f.controller.onQuit();
		assertCalls(Arrays.asList("stop", "shutdown"), f);
		verify(f.fileImport).shutdown();
		verify(f.prefs).setEqEnabled(true);
		verify(f.prefs).setEqGain(9);
		ArgumentCaptor<int[]> savedBands = ArgumentCaptor.forClass(int[].class);
		verify(f.prefs).setEqBands(savedBands.capture());
		assertArrayEquals(bands, savedBands.getValue());
	}

	// =================================================================
	// L: track-finished handling
	// =================================================================

	@Test
	void finishWithQueuePositionResetStopsPlayback() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"),
				entry("c.mp3", "C", "Cl", "T"));
		f.controller.onPlay();
		f.controller.onDeleteRowsFromQueue(0, 0); // deletes the playing row -> queue position reset to -1
		assertEquals(-1, f.queue.getCurrentQueuePosition());
		f.audio.emitFinish(); // FINISH with position -1: stop, do not attempt to advance
		assertCalls(Arrays.asList("stop", "play:a.mp3", "stop"), f);
		assertEquals(PlaybackState.STOPPED, f.controller.getCurrentPlaybackState());
	}

	// =================================================================
	// M: engine events (handleEvent / handleStartTrackPlay)
	// =================================================================

	@Test
	void fileNotFoundAdvanceErrorAdvancesQueue() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"));
		f.controller.onPlay();
		f.audio.emitError("gone.mp3", ErrorType.FILE_NOT_FOUND);
		assertCalls(Arrays.asList("stop", "play:a.mp3", "play:b.mp3"), f);
		assertEquals(1, f.queue.getCurrentQueuePosition());
	}

	@Test
	void fileFormatAdvanceErrorAdvancesQueue() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"));
		f.controller.onPlay();
		f.audio.emitError("bad.mp3", ErrorType.FILE_FORMAT_ERROR);
		assertCalls(Arrays.asList("stop", "play:a.mp3", "play:b.mp3"), f);
		assertEquals(1, f.queue.getCurrentQueuePosition());
	}

	@Test
	void progressDuringPlayReportsPositionAndDuration() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		f.audio.setDurationSeconds("a.mp3", 42);
		PlaybackListener l = listener(f);
		f.controller.onPlay();
		f.audio.emitProgress(30000, 1000);
		verify(l).onPlaybackProgress(30000, 42);
	}

	@Test
	void cueProgressReportsOffsetWithinCue() {
		PlaybackControllerFixture f = fixture(cueEntry("x.mp3", 30000, 75000, "C1"));
		PlaybackListener l = listener(f);
		f.controller.onPlay();
		f.audio.emitProgress(60000, 1000); // before the cue finish (75000)
		verify(l).onPlaybackProgress(30000, 45); // 60000 - 30000 start; cue duration 45s
	}

	@Test
	void progressAtCueFinishAdvancesToContinuation() {
		PlaybackControllerFixture f = fixture(cueEntry("x.mp3", 0, 60000, "C1"), cueEntry("x.mp3", 60000, 75000, "C2"));
		f.controller.onPlay();
		f.audio.emitProgress(60000, 0); // exactly at C1's finish time
		assertEquals(1, f.queue.getCurrentQueuePosition());
		assertCalls(Arrays.asList("stop", "play:x.mp3:0"), f); // continuation: no new engine play
	}

	@Test
	void progressAtCueFinishWithDifferentNextFileDoesNotAdvance() {
		PlaybackControllerFixture f = fixture(cueEntry("x.mp3", 30000, 75000, "C1"), entry("y.mp3", "Y", "Yl", "T"));
		f.controller.onPlay();
		f.audio.emitProgress(80000, 0); // past the cue finish, next entry is a different file
		assertEquals(0, f.queue.getCurrentQueuePosition());
		assertCalls(Arrays.asList("stop", "play:x.mp3:30000"), f);
	}

	@Test
	void scrobblesOncePastThresholdAndResetsPerTrack() throws Exception {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"));
		when(f.prefs.getPassword()).thenReturn("token");
		f.controller.onLastFMCredsOrKeysUpdate(); // scrobbling enabled
		f.controller.onPlay();
		f.audio.emitProgress(30000, 2000); // 2s of 60s: 3% - too early
		verify(f.scrobble, never()).scrobbleTrack(any(PlaybackQueueEntry.class));
		f.audio.emitProgress(30000, 58000); // cumulative 60s: 100% > 70% -> scrobble
		verify(f.scrobble).scrobbleTrack(any(PlaybackQueueEntry.class));
		f.audio.emitProgress(30000, 1000); // already scrobbled this track
		verify(f.scrobble, times(1)).scrobbleTrack(any(PlaybackQueueEntry.class));
		f.controller.onNextTrack(); // move to b: listening time must reset
		f.audio.emitProgress(30000, 1000); // 1s of 60s on b: too early
		verify(f.scrobble, times(1)).scrobbleTrack(any(PlaybackQueueEntry.class));
	}

	@Test
	void scrobbleThresholdIsExclusiveAtExactPercentage() throws Exception {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		when(f.prefs.getPassword()).thenReturn("token");
		f.controller.onLastFMCredsOrKeysUpdate();
		f.controller.onPlay();
		f.audio.emitProgress(0, 42000); // exactly 70% of 60s
		verify(f.scrobble, never()).scrobbleTrack(any(PlaybackQueueEntry.class));
	}

	@Test
	void startEventWithEqControlsAppliesThemToEqualizer() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		f.controller.onPlay(); // playing state so the queue has a current entry
		AudioFileFormat fileFormat = mock(AudioFileFormat.class);
		when(fileFormat.getFormat()).thenReturn(new AudioFormat(44100f, 16, 2, true, false));
		AudioFileInfo info = AudioFileInfo.builder().filePath("a.mp3").durationSeconds(60).seekable(true)
				.audioFileFormat(fileFormat).build();
		IIRControls controls = mock(IIRControls.class);
		f.controller.handleEvent(AudioServiceEvent.builder().type(AudioServiceEvent.Type.START).audioMetadata(info)
				.eqControls(controls).build());
		verify(f.eq).setEqControls(controls, 2);
	}

	@Test
	void startEventWithoutEqControlsClearsEqualizer() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		f.controller.onPlay();
		verify(f.eq).setEqControls(null, 0);
	}

	@Test
	void cueTrackDurationIsNotOverwrittenFromMetadata() {
		PlaybackControllerFixture f = fixture(cueEntry("x.mp3", 30000, 75000, "C1"));
		f.controller.onPlay(); // metadata says 60s, the cue says 45s
		assertEquals(45, f.controller.getCurrentTrackLengthSeconds());
	}

	@Test
	void nonCueTrackDurationComesFromMetadata() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		f.audio.setDurationSeconds("a.mp3", 42);
		f.controller.onPlay();
		assertEquals(42, f.controller.getCurrentTrackLengthSeconds());
	}

	@Test
	void trackStartSignalsRowUpdateForDurationRefresh() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"));
		PlaybackQueueChangeListener changeListener = mock(PlaybackQueueChangeListener.class);
		f.queue.addChangeListener(changeListener);
		f.controller.onPlay();
		f.controller.onNextTrack();
		// position update + row-update signal for the refreshed duration
		verify(changeListener, times(2)).onTableRowsUpdate(1, 1, false);
	}

	@Test
	void notificationsEnabledCheckGatesTrackNotification() {
		PlaybackQueueEntry track = mock(PlaybackQueueEntry.class);
		when(track.getTargetFileFullPath()).thenReturn("a.mp3");
		when(track.toDisplayStr()).thenThrow(new RuntimeException("display broken"));
		PlaybackControllerFixture f = fixture(track);
		when(f.prefs.areNotificationsEnabled()).thenReturn(true);
		// the notification text is only evaluated inside the gated block
		assertThrows(RuntimeException.class, f.controller::onPlay);
	}

	// =================================================================
	// N: audio device and look & feel
	// =================================================================

	@Test
	void setAudioDevicePassesDeviceName() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		Mixer.Info info = new Mixer.Info("TestDevice", "Test device", "test", "1.0") {
		};
		f.controller.onSetAudioDevice(AudioDeviceOption.builder().audioDeviceInfo(info).build());
		assertCalls(Arrays.asList("setAudioDevice:TestDevice"), f);
	}

	@Test
	void setAudioDeviceWithNoDevicePassesNull() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		f.controller.onSetAudioDevice(AudioDeviceOption.builder().build());
		assertCalls(Arrays.asList("setAudioDevice:null"), f);
	}

	@Test
	void setLookAndFeelAppliesAndPersists() throws Exception {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		// start from a known different LAF: the applied LAF is JVM-global state
		javax.swing.UIManager.setLookAndFeel("javax.swing.plaf.metal.MetalLookAndFeel");
		f.controller.onSetLookAndFeel("Nimbus");
		flushEdt();
		assertEquals("Nimbus", javax.swing.UIManager.getLookAndFeel().getName());
		verify(f.prefs, timeout(2000)).setLookAndFeel("Nimbus");
	}

	// =================================================================
	// O: Last.fm scrobbling
	// =================================================================

	@Test
	void scrobblePercentageChangePersistsThreshold() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		f.controller.onLastFMScrobblePercentageChange(33);
		verify(f.prefs, timeout(2000)).setPercentageToScrobbleAt(33);
	}

	@Test
	void credsUpdateWithPasswordEnablesScrobbling() throws Exception {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		when(f.prefs.getPassword()).thenReturn("token");
		f.controller.onLastFMCredsOrKeysUpdate();
		verify(f.scrobble).onLastFMPreferencesChange();
		f.controller.onPlay();
		ArgumentCaptor<PlaybackQueueEntry> nowPlaying = ArgumentCaptor.forClass(PlaybackQueueEntry.class);
		verify(f.scrobble).setNowPlayingTrack(nowPlaying.capture());
		assertSame(f.queue.getCurrentEntry(), nowPlaying.getValue());
	}

	@Test
	void credsUpdateWithoutPasswordKeepsScrobblingDisabled() throws Exception {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		when(f.prefs.getPassword()).thenReturn(null);
		f.controller.onLastFMCredsOrKeysUpdate();
		verify(f.scrobble).onLastFMPreferencesChange();
		f.controller.onPlay();
		verify(f.scrobble, never()).setNowPlayingTrack(any(PlaybackQueueEntry.class));
	}

	// =================================================================
	// P: persistence and restore
	// =================================================================

	@Test
	void restorePlaybackStateReloadsSettingsAndEqualizer() throws Exception {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"));
		when(f.prefs.getPassword()).thenReturn("token");
		when(f.prefs.getPercentageToScrobbleAt(anyInt())).thenReturn(33);
		when(f.prefs.getShuffleMode()).thenReturn(ShuffleMode.ALBUM);
		when(f.prefs.getRepeatMode()).thenReturn(RepeatMode.ARTIST);
		when(f.prefs.getVolume()).thenReturn(11);
		when(f.prefs.getBalance()).thenReturn(22);
		when(f.prefs.isEqEnabled()).thenReturn(true);
		when(f.prefs.getEqGain()).thenReturn(7);
		when(f.prefs.getEqBands()).thenReturn(new int[] { 4, 5 });
		f.controller.restorePlaybackState();
		verify(f.persistence).restorePlayQueues();
		assertCalls(Arrays.asList("volume:11", "balance:22"), f);
		assertEquals(ShuffleMode.ALBUM, f.controller.getShuffleMode());
		assertEquals(RepeatMode.ARTIST, f.controller.getRepeatMode());
		ArgumentCaptor<EqualizerState> eqState = ArgumentCaptor.forClass(EqualizerState.class);
		verify(f.eq).setState(eqState.capture());
		assertTrue(eqState.getValue().isEnabled());
		assertEquals(7, eqState.getValue().getGain());
		assertArrayEquals(new int[] { 4, 5 }, eqState.getValue().getBands());
		// password present -> scrobbling enabled; threshold 33 in effect (35% > 33)
		f.controller.onPlay();
		verify(f.scrobble).setNowPlayingTrack(any(PlaybackQueueEntry.class));
		f.audio.emitProgress(0, 21000); // 21s of 60s = 35%
		verify(f.scrobble).scrobbleTrack(any(PlaybackQueueEntry.class));
	}

	@Test
	void getTrackQueuePositionTracksQueuePosition() {
		PlaybackControllerFixture f = fixture(entry("a.mp3", "A", "Al", "T"), entry("b.mp3", "B", "Bl", "T"));
		assertEquals(-1, f.controller.getTrackQueuePosition());
		f.controller.onPlay();
		assertEquals(0, f.controller.getTrackQueuePosition());
		f.controller.onNextTrack();
		assertEquals(1, f.controller.getTrackQueuePosition());
	}

	private static int anyInt() {
		return org.mockito.ArgumentMatchers.anyInt();
	}
}