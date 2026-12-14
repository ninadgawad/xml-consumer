---
name: bump-version
description: Change the project version (patch, minor, major, or an explicit X.Y.Z) consistently across pom.xml, README.md and CHANGELOG.md. Use when asked to bump, set or check the version.
disable-model-invocation: true
---

# Bump version

Argument: `patch`, `minor`, `major`, an explicit `X.Y.Z`, or `show`. The project follows [Semantic Versioning](https://semver.org/).

## Steps

1. Read the current version from `pom.xml` (the project's own `<version>`, near the top) and verify it matches `CHANGELOG.md`'s latest released heading. If they disagree, stop and report.
2. `show`: print the current version, the latest `v*` tag, and the number of commits since it. Stop.
3. If the argument is not an explicit version, suggest one from the commits since the last tag when asked: a breaking change (`!` or `BREAKING CHANGE`) → major (while below 1.0.0, minor), `feat` → minor, otherwise patch. Tell the user which you chose and why.
4. Refuse versions that are not greater than the current one, or that already exist as a tag.
5. Update every place that holds the version:
   - `pom.xml`: the project `<version>` only. Do not touch dependency or plugin versions. Use `./mvnw -q versions:set -DnewVersion=<new> -DgenerateBackupPoms=false` or edit the single line.
   - `pom.xml`: `project.build.outputTimestamp` set to today's date (`YYYY-MM-DDT00:00:00Z`), so builds stay reproducible.
   - `README.md`: every `xml-consumer-<old>.jar` and `io.github.ninadgawad:xml-consumer:<old>` reference.
   - `CHANGELOG.md`: only if releasing now, see the `cut-release` skill. Do not rename `[Unreleased]` here.
6. Search for leftovers: `grep -rn "<old version>" --include=*.md --include=*.xml --include=*.yml . ` (ignore `target/` and released changelog entries) and report anything left.
7. Run `./mvnw -q verify` and report the result. Do not commit or tag unless asked.
