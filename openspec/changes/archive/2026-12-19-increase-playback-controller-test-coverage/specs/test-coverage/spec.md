# test-coverage Spec Delta

## Purpose

Defines the behaviors the test suite must verify for the playback controller, and the mutation-testing bar the suite must meet.

## ADDED Requirements

### Requirement: Playback State Transition Coverage

The test suite SHALL verify the controller's externally observable playback state transitions: play, pause, resume, stop, and the no-op cases when a gesture is invalid for the current state.

#### Scenario: Play from stopped state

- **WHEN** play is triggered while the controller is STOPPED
- **THEN** the test suite verifies the first queue track starts and the state becomes PLAYING

#### Scenario: Play while already playing is a no-op

- **WHEN** play is triggered while the controller is PLAYING
- **THEN** the test suite verifies no additional engine calls are made

#### Scenario: Pause toggles to resumed state

- **WHEN** pause-then-play (play/pause toggle) is triggered from PLAYING
- **THEN** the test suite verifies the state becomes PAUSED and the engine pauses

#### Scenario: Stop resets state

- **WHEN** stop is triggered from PLAYING or PAUSED
- **THEN** the test suite verifies the state becomes STOPPED and playback position resets

### Requirement: Track Navigation Coverage

The test suite SHALL verify track navigation: advancing to the next track, going to the previous track, selecting a track by queue position, and the boundary behavior at the ends of the queue.

#### Scenario: Next track advances the queue

- **WHEN** next-track is triggered mid-queue
- **THEN** the test suite verifies the following track starts and its position is reported

#### Scenario: Next track at the last position stops

- **WHEN** next-track is triggered on the last queue position
- **THEN** the test suite verifies playback stops

#### Scenario: Previous track at the first position is a no-op

- **WHEN** previous-track is triggered on the first queue position
- **THEN** the test suite verifies no track change occurs

#### Scenario: Track selection by index

- **WHEN** a track is selected by queue position
- **THEN** the test suite verifies that track starts and the reported position matches

### Requirement: Queue Management Coverage

The test suite SHALL verify queue management operations: adding, renaming, and removing queue entries, and dropping files or queue rows into the queue.

#### Scenario: Dropping rows inside the queue reorders them

- **WHEN** queue rows are dropped inside the queue at an insert position
- **THEN** the test suite verifies the rows move to the new position and the queue order is reported

#### Scenario: Deleting rows from the queue

- **WHEN** a range of queue rows is deleted
- **THEN** the test suite verifies those rows are removed and the queue is unchanged otherwise

#### Scenario: Dropping files into the queue imports them

- **WHEN** files are dropped onto the queue at a position
- **THEN** the test suite verifies the files are imported as queue entries at that position

### Requirement: Seek and Cue-Sheet Coverage

The test suite SHALL verify seeking within a track and cue-sheet track handling: offset playback from the cue start, and advancing to the next track when a cue-sheet track finishes.

#### Scenario: Seek on a normal track

- **WHEN** a seek is triggered at a position in seconds
- **THEN** the test suite verifies the engine seeks to the corresponding time

#### Scenario: Seek on a cue-sheet track offsets from cue start

- **WHEN** a seek is triggered on a cue-sheet track
- **THEN** the test suite verifies the seek is relative to the cue start time

#### Scenario: Cue-sheet track finish advances

- **WHEN** a cue-sheet track finishes
- **THEN** the test suite verifies the next track starts

### Requirement: Audio Device and Look-and-Feel Coverage

The test suite SHALL verify audio device selection and look-and-feel configuration changes.

#### Scenario: Setting the audio device

- **WHEN** an audio device is selected
- **THEN** the test suite verifies the device is passed to the audio engine

#### Scenario: Setting the look and feel

- **WHEN** a look-and-feel identifier is set
- **THEN** the test suite verifies the identifier is applied

### Requirement: Last.fm Scrobbling Integration Coverage

The test suite SHALL verify Last.fm integration: the scrobble percentage threshold option, credentials/keys updates, now-playing and scrobble calls, and that scrobbling is disabled by default.

#### Scenario: Scrobbling disabled by default

- **WHEN** no scrobble percentage option has been set
- **THEN** the test suite verifies scrobbling is disabled

#### Scenario: Scrobble percentage option change

- **WHEN** a scrobble percentage option is set
- **THEN** the test suite verifies the threshold is updated

#### Scenario: Credentials or keys update

- **WHEN** Last.fm credentials or keys are updated
- **THEN** the test suite verifies the credentials service is notified

### Requirement: State Persistence Coverage

The test suite SHALL verify saving and restoring playback state (track, position, volume, balance, shuffle, repeat, auto-stop) and equalizer state.

#### Scenario: Saving playback state

- **WHEN** the controller saves playback state
- **THEN** the test suite verifies the current track, position, and settings are persisted

#### Scenario: Restoring playback state

- **WHEN** the controller restores playback state
- **THEN** the test suite verifies the persisted track, position, and settings are reloaded

#### Scenario: Saving and restoring equalizer state

- **WHEN** the controller saves or restores equalizer state
- **THEN** the test suite verifies the equalizer service is invoked with the stored state

### Requirement: Engine Event Coverage

The test suite SHALL verify the controller's handling of engine events: START, PROGRESS, ERROR, FINISH, and DATALINE_CHANGE, including the resulting state and queue behavior for each.

#### Scenario: Error event does not advance the queue

- **WHEN** an ERROR event is received for the current track
- **THEN** the test suite verifies the queue position is unchanged

#### Scenario: Progress event updates scrobble threshold

- **WHEN** a PROGRESS event is received
- **THEN** the test suite verifies the scrobble threshold logic is exercised

#### Scenario: Finish event triggers next track

- **WHEN** a FINISH event is received
- **THEN** the test suite verifies the next track starts or playback stops at the queue end

### Requirement: Mutation Score

The test suite SHALL kill every mutant in `PlaybackControllerImpl` as measured by PIT mutation testing: no mutant may remain NO_COVERAGE or SURVIVED.

#### Scenario: Mutation report shows no surviving mutants

- **WHEN** `mvn pitest:mutationCoverage` is run against the test suite
- **THEN** the mutation report shows 0 NO_COVERAGE and 0 SURVIVED mutants for `PlaybackControllerImpl`