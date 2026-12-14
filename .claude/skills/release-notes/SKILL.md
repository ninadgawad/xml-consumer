---
name: release-notes
description: Update the [Unreleased] section of CHANGELOG.md from commits made since the last release tag. Use after new commits or before a push, or when asked for release notes or a changelog update.
---

# Release notes

Keep `CHANGELOG.md` ([Keep a Changelog](https://keepachangelog.com/en/1.1.0/) format) current.

## Steps

1. Find the baseline: `git describe --tags --abbrev=0 --match "v*"`. If there is no tag, use the first commit.
2. List what changed: `git log <baseline>..HEAD --no-merges --format="%h %s"`.
3. Read the current `## [Unreleased]` section so you only add what is missing. Never duplicate an entry or touch released sections.
4. Map Conventional Commit types to sections:
   - `feat` → **Added**
   - `fix` → **Fixed**
   - `refactor`, `perf` → **Changed**
   - `deprecate` → **Deprecated**; removals → **Removed**
   - `security`, or fixes to XXE/entity/size-limit handling → **Security**
   - A `!` after the type or a `BREAKING CHANGE:` footer → **Changed**, with the entry starting "**Breaking:**"
   - Skip `docs`, `test`, `ci`, `chore`, `build` unless users would notice.
5. Write entries for a library user, not a developer: say what changed, not which commit. Keep lines under 100 characters and use the sections in this order: Added, Changed, Deprecated, Removed, Fixed, Security. Omit empty sections.
6. Edit `CHANGELOG.md` only. Show the user the diff. Do not commit unless asked.

## Notes

- Mention the affected feed or area (`alerts`, `quakes`, `label`, `metar`, `cli`, `http`, `security`) when it helps.
- If the commit history is unclear about a change, read the diff (`git show <hash>`) rather than guessing.
