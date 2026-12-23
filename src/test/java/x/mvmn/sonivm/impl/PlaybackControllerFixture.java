package x.mvmn.sonivm.impl;

import java.util.Arrays;
import java.util.List;

import org.mockito.Mockito;
import org.springframework.test.util.ReflectionTestUtils;

import x.mvmn.sonivm.eq.SonivmEqualizerService;
import x.mvmn.sonivm.lastfm.LastFMScrobblingService;
import x.mvmn.sonivm.playqueue.PlaybackQueueEntry;
import x.mvmn.sonivm.playqueue.PlaybackQueueEntry.TrackMetadata;
import x.mvmn.sonivm.playqueue.PlaybackQueueFileImportService;
import x.mvmn.sonivm.playqueue.PlaybackQueueChangeListener;
import x.mvmn.sonivm.playqueue.PlaybackQueuePersistenceService;
import x.mvmn.sonivm.playqueue.impl.PlaybackQueueServiceImpl;
import x.mvmn.sonivm.prefs.PreferencesService;

/**
 * Wires a bare {@link PlaybackControllerImpl} (no Spring context): the 7 {@code @Autowired}
 * fields are injected reflectively, then the {@code @PostConstruct} listener registration runs.
 *
 * <p>
 * Deps: one hand-rolled {@link FakeAudioService} (stateful event source), the REAL
 * {@link PlaybackQueueServiceImpl}, and Mockito mocks for the remaining 5 leaf services.
 * </p>
 */
public class PlaybackControllerFixture {

    public final PlaybackControllerImpl controller = new PlaybackControllerImpl();
    public final FakeAudioService audio = new FakeAudioService(60);
    public final PlaybackQueueServiceImpl queue = new PlaybackQueueServiceImpl();
    public final PreferencesService prefs = Mockito.mock(PreferencesService.class);
    public final SonivmEqualizerService equalizerService = Mockito.mock(SonivmEqualizerService.class);
    public final LastFMScrobblingService lastFMScrobblingService = Mockito.mock(LastFMScrobblingService.class);
    public final PlaybackQueuePersistenceService persistenceService = Mockito.mock(PlaybackQueuePersistenceService.class);
    public final PlaybackQueueFileImportService fileImportService = Mockito.mock(PlaybackQueueFileImportService.class);

    public PlaybackControllerFixture() {
        ReflectionTestUtils.setField(controller, "playbackQueuePersistenceService", persistenceService);
        ReflectionTestUtils.setField(controller, "audioService", audio);
        ReflectionTestUtils.setField(controller, "playbackQueueService", queue);
        ReflectionTestUtils.setField(controller, "playbackQueueFileImportService", fileImportService);
        ReflectionTestUtils.setField(controller, "preferencesService", prefs);
        ReflectionTestUtils.setField(controller, "lastFMScrobblingService", lastFMScrobblingService);
        ReflectionTestUtils.setField(controller, "equalizerService", equalizerService);
        controller.initPostConstruct();
    }

    /** Adds entries to the (single, viewed) queue. */
    public PlaybackControllerFixture withEntries(PlaybackQueueEntry... entries) {
        queue.addRows(Arrays.asList(entries));
        return this;
    }

    /** Queue rows as a list (viewed queue 0), for assertions on order/contents. */
    public List<PlaybackQueueEntry> rows() {
        return queue.getCopyOfQueue(0);
    }

    /** A plain audio file entry (60 s); title/artist/album/genre metadata. */
    public static PlaybackQueueEntry entry(String fullPath, String artist, String album, String title) {
        return PlaybackQueueEntry.builder()
                .targetFileFullPath(fullPath)
                .targetFileName(fileName(fullPath))
                .trackMetadata(TrackMetadata.builder().artist(artist).album(album).title(title).build())
                .duration(60)
                .build();
    }

    /** A plain audio file entry with genre metadata. */
    public static PlaybackQueueEntry entry(String fullPath, String artist, String album, String title, String genre) {
        return PlaybackQueueEntry.builder()
                .targetFileFullPath(fullPath)
                .targetFileName(fileName(fullPath))
                .trackMetadata(TrackMetadata.builder().artist(artist).album(album).title(title).genre(genre).build())
                .duration(60)
                .build();
    }

    /** A cue-sheet segment of {@code fullPath}; its duration is derived from the cue range. */
    public static PlaybackQueueEntry cueEntry(String fullPath, int startMillis, int finishMillis, String title) {
        return PlaybackQueueEntry.builder()
                .targetFileFullPath(fullPath)
                .targetFileName(fileName(fullPath))
                .cueSheetTrack(true)
                .cueSheetTrackStartTimeMillis(startMillis)
                .cueSheetTrackFinishTimeMillis(finishMillis)
                .trackMetadata(TrackMetadata.builder().title(title).build())
                .build();
    }

    private static String fileName(String fullPath) {
        int idx = fullPath.lastIndexOf('/');
        return fullPath.substring(idx + 1);
    }
}
