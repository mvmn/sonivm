# Proposal: Add PIT Mutation Testing

## What

Add PIT (pitest) mutation testing to measure how well the existing test suite covers the production code, with a focus on `PlaybackControllerImpl`.

## Why

The current test suite has limited coverage verification. Mutation testing will:
- Identify gaps in test coverage that line coverage alone misses
- Validate that tests actually assert behavior (not just execute code)
- Provide a concrete metric (mutation score) to track test quality improvements

## Scope

- Add PIT mutation testing plugin to the Maven build
- Configure PIT to target the existing test suite
- Generate mutation coverage reports
- No changes to production code or test code (measurement only)

## Out of scope

- Adding new tests to improve mutation score
- Modifying the existing test suite
- Changing production code behavior