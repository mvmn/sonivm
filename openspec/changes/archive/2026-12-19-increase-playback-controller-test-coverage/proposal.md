# Proposal: Increase Playback Controller Test Coverage

## Why

PIT mutation testing shows `PlaybackControllerImpl` has a mutation score of only 43.8% (96 of 219 mutants killed; test strength 72%, 96 of 133 covered mutants). 86 mutants sit in code paths no test ever executes (NO_COVERAGE), and 37 survive because the tests that reach them don't assert their behavior. Mutation testing pinpoints the untested code paths — queue row operations, track selection, engine event handling (PROGRESS/START/ERROR/FINISH/DATALINE_CHANGE), audio device and look-and-feel configuration, Last.fm integration, and state persistence — that need coverage.

## What Changes

- Add JUnit 5 test methods to the existing `PlaybackControllerImplGoldenTest` suite covering the untested and weakly-tested code paths of `PlaybackControllerImpl`.
- No changes to production code; no changes to existing test expectations.
- Re-run PIT mutation testing and verify the surviving mutants are killed.

## Capabilities

### New Capabilities

- `test-coverage`: Requirements that the test suite verifies the externally observable behavior of `PlaybackControllerImpl` — playback state transitions, track navigation, queue management, seek and cue-sheet handling, audio device and look-and-feel configuration, Last.fm scrobbling integration, state persistence, and engine event handling — plus the mutation-testing bar the suite must meet.