# Tasks: Increase Playback Controller Test Coverage

Each task writes tests for one method of `PlaybackControllerImpl` in `PlaybackControllerImplGoldenTest.java` (reusing the existing `PlaybackControllerFixture`, `FakeAudioService`, and helper methods), then verifies by running the suite and re-running PIT. Verification for every task: `mvn test` passes, and `mvn pitest:mutationCoverage` reports no uncovered mutations for the targeted method — 0 NO_COVERAGE and 0 SURVIVED mutants.

## 1. Queue management: add, rename, remove

- [x] 1.1 Write tests for `onQueueAdd`: assert the entry is added to the queue at the correct position and the queue state is updated as expected. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `onQueueAdd`.
- [x] 1.2 Write tests for `onQueueRename`: assert the entry's metadata is updated and the queue state is updated as expected. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `onQueueRename`.
- [x] 1.3 Write tests for `onQueueRemove`: assert the entry is removed from the queue and the remaining queue is unchanged. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `onQueueRemove`.

## 2. Queue management: drop files and rows

- [x] 2.1 Write tests for `onDropFilesToQueue`: assert files are imported as queue entries at the drop position. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `onDropFilesToQueue`.
- [x] 2.2 Write tests for `onDropQueueRowsInsideQueue`: assert rows move to the insert position and the queue order is reported. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `onDropQueueRowsInsideQueue`.
- [x] 2.3 Write tests for `onDeleteRowsFromQueue`: assert the row range is removed and the rest of the queue is unchanged. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `onDeleteRowsFromQueue`.

## 3. Track navigation and selection

- [x] 3.1 Write tests for `onTrackSelect`: assert the selected track starts and the reported queue position matches. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `onTrackSelect`.
- [x] 3.2 Write tests for `doNextTrack`: assert the full call sequence for next at mid-queue, at the last position (stops), and at the first position. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `doNextTrack`.
- [x] 3.3 Write tests for `switchToTrack`: assert the track-switching sequence and the queue position updates. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `switchToTrack`.
- [x] 3.4 Write tests for `tryPlayFromStartOfQueue`: assert playback starts from the first queue position. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `tryPlayFromStartOfQueue`.
- [x] 3.5 Write tests for `onNextTrack`: assert the next track starts and the queue position advances. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `onNextTrack`.
- [x] 3.6 Write tests for `onPreviousTrack`: assert the previous track starts and the queue position decrements. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `onPreviousTrack`.

## 4. Playback control

- [x] 4.1 Write tests for `onPause`: assert pause-while-playing pauses the engine and updates state, and pause-while-paused is a no-op. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `onPause`.
- [x] 4.2 Write tests for `doStop`: assert stop resets the playback state and position. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `doStop`.
- [x] 4.3 Write tests for `repeatCurrentTrack`: assert the current track replays when repeat is enabled. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `repeatCurrentTrack`.
- [x] 4.4 Write tests for `onQuit`: assert quit stops playback and saves state. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `onQuit`.

## 5. Seek and cue-sheet handling

- [x] 5.1 Write tests for `onTrackFinished`: assert the next track starts when a cue-sheet track finishes. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `onTrackFinished`.

## 6. Engine event handling

- [x] 6.1 Write tests for `handleEvent`: assert the scrobble threshold is exercised for PROGRESS events and the state is updated; assert ERROR does not advance the queue and FINISH triggers the next track or stops. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `handleEvent`.
- [x] 6.2 Write tests for `handleStartTrackPlay`: assert the track-play start sequence (now-playing, metadata, engine calls). Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `handleStartTrackPlay`.

## 7. Audio device and look-and-feel configuration

- [x] 7.1 Write tests for `onSetAudioDevice`: assert the device is passed to the audio engine. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `onSetAudioDevice`.
- [x] 7.2 Write tests for `onSetLookAndFeel`: assert the look-and-feel identifier is applied. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `onSetLookAndFeel`.

## 8. Last.fm scrobbling integration

- [x] 8.1 Write tests for `onLastFMScrobblePercentageChange`: assert the scrobble threshold is updated. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `onLastFMScrobblePercentageChange`.
- [x] 8.2 Write tests for `onLastFMCredsOrKeysUpdate`: assert the credentials service is notified. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `onLastFMCredsOrKeysUpdate`.
- [x] 8.3 Write tests for `lastFmSetNowPlaying`: assert the scrobbling service is called with the correct track info. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `lastFmSetNowPlaying`.
- [x] 8.4 Write tests for `lastFmScrobble`: assert scrobbling is disabled by default and the service is called when enabled. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `lastFmScrobble`.

## 9. State persistence

- [x] 9.1 Write tests for `restorePlaybackState`: assert the persisted track, position, volume, balance, shuffle, repeat, and auto-stop are reloaded. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `restorePlaybackState`.
- [x] 9.2 Write tests for `savePlaybackState`: assert the current track, position, and settings are persisted. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `savePlaybackState`.
- [x] 9.3 Write tests for `saveEqState`: assert the equalizer service is invoked with the stored state. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `saveEqState`.
- [x] 9.4 Write tests for `restoreEqState`: assert the equalizer state is reloaded. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `restoreEqState`.
- [x] 9.5 Write tests for `getTrackQueuePosition`: assert it returns the current queue position. Verify: `mvn test` passes and PIT reports 0 NO_COVERAGE and 0 SURVIVED for `getTrackQueuePosition`.

## 10. Integration check

- [x] 10.1 Run the full test suite and mutation report: `mvn test` and `mvn pitest:mutationCoverage`. Verify: all tests pass and the `PlaybackControllerImpl` mutation report shows 0 NO_COVERAGE and 0 SURVIVED mutants (no uncovered mutations, modulo equivalent mutants).