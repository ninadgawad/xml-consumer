---
name: cut-release
description: Prepare and tag a release, which means bumping the version, turning CHANGELOG [Unreleased] into a dated release, committing, tagging vX.Y.Z and optionally pushing. Use only when the user asks to release or publish a version.
disable-model-invocation: true
---

# Cut a release

Argument: the version or bump type (`patch`, `minor`, `major`, `X.Y.Z`).

This publishes work, so confirm with the user before each of the commit, tag and push steps.

## Steps

1. Preconditions: on the default branch, clean working tree, up to date with the remote (`git fetch` then `git status -sb`). If not, stop and say what is wrong.
2. Run the `release-notes` skill so `[Unreleased]` is complete. Stop if it is empty.
3. Run the `bump-version` skill with the argument.
4. In `CHANGELOG.md`:
   - Rename `## [Unreleased]` to `## [X.Y.Z] - YYYY-MM-DD` (today's date) and add a fresh empty `## [Unreleased]` above it.
   - Update the link references at the bottom: `[Unreleased]` compares `vX.Y.Z...HEAD`, and add `[X.Y.Z]` pointing at the previous tag comparison (`vOLD...vX.Y.Z`), or the release page for the first release.
5. Run `./mvnw verify`. Stop on any failure.
6. Show `git diff --stat` and the changelog entry, then ask before committing with `chore(release): X.Y.Z`.
7. After approval, create an annotated tag: `git tag -a vX.Y.Z -m "xml-consumer X.Y.Z"`.
8. Ask before pushing, then `git push` and `git push origin vX.Y.Z`. Never force-push or move an existing tag.
9. Offer the changelog entry as the GitHub release body (`gh release create vX.Y.Z --notes-file ...`), but only run it if asked.
