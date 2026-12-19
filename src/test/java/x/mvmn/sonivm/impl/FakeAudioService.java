package x.mvmn.sonivm.impl;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import x.mvmn.sonivm.audio.AudioFileInfo;
import x.mvmn.sonivm.audio.AudioService;
import x.mvmn.sonivm.audio.AudioServiceEvent;
import x.mvmn.sonivm.audio.AudioServiceEvent.ErrorType;
import x.mvmn.sonivm.audio.AudioServiceEventListener;

/**
 * Deterministic in-memory stand-in for the real audio engine (Layer 2 driver).
 *
 * <p>
 * Unlike a Mockito mock, it can <em>fire</em> the same {@link AudioServiceEvent}s the real engine
 * emits (START on play, FINISH on file end, PROGRESS ticks, ERRORs), so tests can drive
 * {@link PlaybackControllerImpl#handleEvent} with realistic inputs. Every call made on it is
 * recorded in {@link #calls()}, so tests can pin the exact golden sequence of engine calls
 * (stop/play-with-offset/pause/resume/seek/…).
 * </p>
 */
public class FakeAudioService implements AudioService {

    private final List<String> calls = new CopyOnWriteArrayList<>();
    private final List<AudioServiceEventListener> listeners = new CopyOnWriteArrayList<>();
    private final Map<String, Integer> durationsSeconds = new ConcurrentHashMap<>();

    private volatile boolean paused = false;
    private volatile boolean playing = false;
    private volatile boolean stopped = true;
    private volatile int volumePercentage = 80;
    private volatile int balance = 50;
    private volatile boolean useEqualizer = false;
    private volatile File currentFile;

    public FakeAudioService(int defaultDurationSeconds) {
        durationsSeconds.put("<default>", defaultDurationSeconds);
    }

    // ------------------------------------------------------------------
    // test accessors / event emitters
    // ------------------------------------------------------------------

    /** All calls recorded on this fake, in order, e.g. {@code [stop, play:a.mp3:30000]}. */
    public List<String> calls() {
        return calls;
    }

    public void setDefaultDurationSeconds(int seconds) {
        durationsSeconds.put("<default>", seconds);
    }

    public void setDurationSeconds(String fileName, int seconds) {
        durationsSeconds.put(fileName, seconds);
    }

    public File currentFile() {
        return currentFile;
    }

    /** Emits a START event for {@code file} (as the real engine does after {@code play(...)}). */
    public void emitStart(File file) {
        currentFile = file;
        emit(AudioServiceEvent.Type.START, file);
    }

    /** Emits a FINISH event (real engine fires one when the file reaches its end). */
    public void emitFinish() {
        emit(AudioServiceEvent.Type.FINISH, currentFile);
    }

    /** Emits a PROGRESS tick; position/delta in milliseconds, as reported by the real engine. */
    public void emitProgress(long positionMillis, long deltaMillis) {
        AudioServiceEvent.AudioServiceEventBuilder event = baseEvent(AudioServiceEvent.Type.PROGRESS);
        emit(event.playbackPositionMilliseconds(positionMillis).playbackDeltaMilliseconds(deltaMillis).build());
    }

    /** Emits an ERROR event of the given type. */
    public void emitError(String error, ErrorType errorType) {
        emit(AudioServiceEvent.Type.ERROR, currentFile,
                baseEvent(AudioServiceEvent.Type.ERROR).error(error).errorType(errorType).build());
    }

    private AudioServiceEvent.AudioServiceEventBuilder baseEvent(AudioServiceEvent.Type type) {
        AudioServiceEvent.AudioServiceEventBuilder event = AudioServiceEvent.builder().type(type);
        if (currentFile != null) {
            event.audioMetadata(metadataFor(currentFile));
        }
        return event;
    }

    private void emit(AudioServiceEvent.Type type, File file) {
        emit(baseEvent(type).audioMetadata(file != null ? metadataFor(file) : null).build());
    }

    private void emit(AudioServiceEvent.Type type, File file, AudioServiceEvent event) {
        emit(event);
    }

    private void emit(AudioServiceEvent event) {
        for (AudioServiceEventListener listener : listeners) {
            listener.handleEvent(event);
        }
    }

    private AudioFileInfo metadataFor(File file) {
        Integer duration = durationsSeconds.getOrDefault(file.getName(), durationsSeconds.get("<default>"));
        return AudioFileInfo.builder().filePath(file.getPath()).durationSeconds(duration).seekable(true).build();
    }

    // ------------------------------------------------------------------
    // AudioService implementation
    // ------------------------------------------------------------------

    @Override
    public void setAudioDevice(String soundDeviceName) {
        calls.add("setAudioDevice:" + soundDeviceName);
    }

    @Override
    public void play(File file) {
        doPlay(file, null);
    }

    @Override
    public void play(File file, int startFromMilliseconds) {
        doPlay(file, startFromMilliseconds);
    }

    private void doPlay(File file, Integer startFromMilliseconds) {
        calls.add("play:" + file.getName() + (startFromMilliseconds != null ? ":" + startFromMilliseconds : ""));
        playing = true;
        paused = false;
        stopped = false;
        currentFile = file;
        emitStart(file);
    }

    @Override
    public void pause() {
        if (playing && !paused) {
            playing = false;
            paused = true;
            calls.add("pause");
            emit(AudioServiceEvent.Type.PAUSE, currentFile);
        }
    }

    @Override
    public void resume() {
        if (paused) {
            paused = false;
            playing = true;
            calls.add("resume");
            emit(AudioServiceEvent.Type.RESUME, currentFile);
        }
    }

    @Override
    public void stop() {
        playing = false;
        paused = false;
        stopped = true;
        calls.add("stop");
        emit(AudioServiceEvent.Type.STOP, currentFile);
    }

    @Override
    public void seek(int milliseconds) {
        calls.add("seek:" + milliseconds);
    }

    @Override
    public void shutdown() {
        playing = false;
        paused = false;
        stopped = true;
        calls.add("shutdown");
    }

    @Override
    public void setVolumePercentage(int volumePercent) {
        calls.add("volume:" + volumePercent);
        volumePercentage = volumePercent;
    }

    @Override
    public int getVolumePercentage() {
        return volumePercentage;
    }

    @Override
    public void setBalanceLR(int zeroToHundred) {
        calls.add("balance:" + zeroToHundred);
        balance = zeroToHundred;
    }

    @Override
    public int getBalanceLR() {
        return balance;
    }

    @Override
    public void addPlaybackEventListener(AudioServiceEventListener playbackEventListener) {
        listeners.add(playbackEventListener);
    }

    @Override
    public void removePlaybackEventListener(AudioServiceEventListener playbackEventListener) {
        listeners.remove(playbackEventListener);
    }

    @Override
    public void removeAllPlaybackEventListeners() {
        listeners.clear();
    }

    @Override
    public boolean isPaused() {
        return paused;
    }

    @Override
    public boolean isPlaying() {
        return playing;
    }

    @Override
    public boolean isStopped() {
        return stopped;
    }

    @Override
    public boolean isUseEqualizer() {
        return useEqualizer;
    }

    @Override
    public void setUseEqualizer(boolean useEq) {
        useEqualizer = useEq;
    }
}
