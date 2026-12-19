# Design: Increase Playback Controller Test Coverage

## Context

`PlaybackControllerImpl` is the central playback engine controller: it owns track navigation, queue operations, engine event handling, audio device/look-and-feel configuration, Last.fm scrobbling, and state persistence. The existing test suite (`PlaybackControllerImplGoldenTest`, 41 test methods, 610 lines) pins current behavior via characterization tests that assert the exact recorded sequence of audio-engine calls.

PIT mutation testing (already configured in `pom.xml`) measures test effectiveness. Current baseline for `PlaybackControllerImpl`: 219 mutants, 96 killed (43.8% mutation coverage; test strength 72%, 96 of 133 covered mutants), 86 NO_COVERAGE (code no test executes), 37 SURVIVED (tests reach the code but don't assert its behavior).

Test infrastructure already exists and is reusable:
- `PlaybackControllerFixture` — wires a bare `PlaybackControllerImpl` with the real `PlaybackQueueServiceImpl`, a hand-rolled `FakeAudioService` (stateful event source that records every call), and Mockito mocks for the remaining services.
- `FakeAudioService` — fires the same `AudioServiceEvent`s the real engine emits and records calls for assertion.
- Helper methods in the golden test: `fixture(...)`, `entry(...)`, `cueEntry(...)`, `listener(...)`, `assertCalls(...)`, `assertLastCallIn(...)`, `flushEdt(...)`.

## Goals / Non-Goals

**Goals:**
- Raise the mutation score of `PlaybackControllerImpl` by eliminating NO_COVERAGE and SURVIVED mutants.
- Cover the untested code paths identified by mutation testing: queue row operations, track selection, engine event handling (PROGRESS/START/ERROR/FINISH/DATALINE_CHANGE), audio device and look-and-feel configuration, Last.fm integration, and state persistence.
- Keep the test suite as a regression baseline: after coverage work, the same expected call sequences must still hold.

**Non-Goals:**
- Changing production code behavior.
- Modifying existing test expectations.
- Adding new test frameworks or dependencies (JUnit 5, Mockito, and PIT are already present).
- Covering classes other than `PlaybackControllerImpl` (the request names this class specifically).

## Decisions

### 1. Test structure: extend the existing golden test file

Add new test methods to `PlaybackControllerImplGoldenTest.java` rather than creating a separate file. Rationale:
- The fixture and helper methods (`fixture(...)`, `entry(...)`, `cueEntry(...)`, `assertCalls(...)`, `flushEdt(...)`) are already defined in that file and are package-private static methods — a new file would have to duplicate or re-import them.
- Keeping all `PlaybackControllerImpl` tests in one file preserves the "golden" characterization baseline: the same suite that pinned current behavior also verifies the new coverage.
- The file is organized into lettered sections (A: start/stop/pause, etc.); new sections continue that structure.

Alternative considered: a separate `PlaybackControllerImplCoverageTest.java`. Rejected because it would duplicate the fixture/helper setup and split the characterization baseline across two files.

### 2. Use mutation testing to drive the task list

The task list is derived from the PIT mutation report (`target/pit-reports/mutations.xml`), grouped by method. Each task group targets the methods with NO_COVERAGE or SURVIVED mutants, writes tests that exercise those paths, and re-runs PIT to verify the mutants are killed.

Per-method mutation counts (from `mutations.xml`), for the methods with uncovered or weakly-covered paths:
- `doNextTrack` (36 mutants, 24 not killed), `handleEvent` (29, 25), `switchToTrack` (23, 6), `handleStartTrackPlay` (9, 8)
- `onDropQueueRowsInsideQueue` (8, 8 NO_COVERAGE), `onDeleteRowsFromQueue` (3, 3), `saveEqState` (3, 3)
- `onSetAudioDevice` (2, 2), `onSetLookAndFeel` (2, 2), `onLastFMCredsOrKeysUpdate` (2, 2)
- `onQueueAdd`/`onQueueRename`/`onQueueRemove` (1 each), `onTrackSelect` (1), `onDropFilesToQueue` (1), `onLastFMScrobblePercentageChange` (1)
- `restorePlaybackState` (5 SURVIVED — tests exist but don't assert), `getTrackQueuePosition` (1 SURVIVED), `onPause` (4, 3 NO_COVERAGE)

### 3. Verification loop

Each task group ends with: run `mvn test` to confirm the new tests pass, then run `mvn pitest:mutationCoverage` and check that the targeted mutants are killed (NO_COVERAGE/SURVIVED count for those methods drops to 0).

## Risks / Trade-offs

- **Equivalent mutants**: some mutants may be semantically equivalent (the mutation doesn't change observable behavior) and can't be killed by any test. If the mutation score can't reach 100% due to equivalent mutants, that is a limitation of the metric, not the tests. The task list targets eliminating NO_COVERAGE and non-equivalent SURVIVED mutants.
- **Test suite growth**: the golden test file is already 610 lines. Adding comprehensive coverage will grow it further. This is a trade-off: a single file keeps the characterization baseline in one place, at the cost of file length.
- **FakeAudioService fidelity**: the fake engine must fire the same events as the real engine for event-handling tests to be meaningful. The existing `FakeAudioService` is already used by the current suite, so this risk is already mitigated.