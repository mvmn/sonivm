# Tasks: Add PIT Mutation Testing

## 1. Add PIT plugin to pom.xml

- [ ] 1.1 Add pitest-maven plugin to `<build><plugins>` section
- [ ] 1.2 Configure targetClasses to include `x.mvmn.sonivm.*`
- [ ] 1.3 Configure targetTests to include `x.mvmn.sonivm.*`
- [ ] 1.4 Set output formats to HTML and XML

## 2. Verify mutation testing works

- [ ] 2.1 Run `mvn pitest:mutationCoverage` to execute mutation testing
- [ ] 2.2 Verify HTML reports are generated in `target/pit-reports/`
- [ ] 2.3 Check mutation score and identify any surviving mutants

## 3. Review results

- [ ] 3.1 Review mutation coverage for `PlaybackControllerImpl`
- [ ] 3.2 Note surviving mutants that indicate test gaps
- [ ] 3.3 Document baseline mutation score for future comparison