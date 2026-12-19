# Design: PIT Mutation Testing

## Approach

Add the PIT (pitest) Maven plugin to the project's build configuration. PIT will analyze the existing test suite and measure how effectively the tests cover the production code by introducing mutations and checking if tests detect them.

## Key Decisions

### 1. Plugin choice: PIT (pitest)

PIT is the standard mutation testing tool for Java/Maven projects. It integrates directly with the Maven build lifecycle and generates HTML reports showing:
- Mutation score (percentage of mutants killed by tests)
- Which mutations survived (indicating test gaps)
- Per-class and per-method coverage metrics

### 2. Configuration scope

Target the entire project's source structures for mutation testing:
- **Source classes**: `src/main/java/x/mvmn/sonivm/` (all production code)
- **Test classes**: `src/test/java/x/mvmn/sonivm/` (existing tests)
- **Focus class**: `PlaybackControllerImpl` (primary target as requested)

### 3. Report output

PIT generates reports in `target/pit-reports/` with:
- HTML visualization of mutation results
- XML results for CI/CD integration
- Per-mutation details showing which lines were modified

## Implementation

Add to `pom.xml` inside `<build><plugins>`:

```xml
<plugin>
    <groupId>org.pitest</groupId>
    <artifactId>pitest-maven</artifactId>
    <version>1.16.1</version>
    <configuration>
        <targetClasses>
            <param>x.mvmn.sonivm.*</param>
        </targetClasses>
        <targetTests>
            <param>x.mvmn.sonivm.*</param>
        </targetTests>
        <mutators>
            <mutator>DEFAULTS</mutator>
        </mutators>
        <outputFormats>
            <outputFormat>HTML</outputFormat>
            <outputFormat>XML</outputFormat>
        </outputFormats>
    </configuration>
</plugin>
```

## Verification

1. Run `mvn pitest:mutationCoverage` to execute mutation testing
2. Review generated HTML reports in `target/pit-reports/`
3. Verify mutation score and identify surviving mutants