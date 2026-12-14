# Contributing

Thanks for helping. Bug reports, feed requests and pull requests are all welcome.
Please follow the [Code of Conduct](CODE_OF_CONDUCT.md). Report security problems
[privately](SECURITY.md), not in an issue.

## Setup

You need JDK 21 or newer. Maven comes with the wrapper.

```bash
./mvnw verify            # offline tests, coverage check, format check
./mvnw spotless:apply    # fix formatting
./mvnw verify -Plive     # also read the real feeds (needs the network)
```

## Ground rules

- **No runtime dependencies.** Test-scoped dependencies only.
- **Create XML parsers only through `XmlSecurity`.** A test enforces this.
- **Build from real data.** Download a sample of the feed and look at it before writing a parser.
- **Test offline.** Add a trimmed fixture (under 50 KB) with edge cases, and hostile-document tests.
- **Warnings fail the build** (`-Xlint:all -Werror`).

## Adding a feed

1. Add a package with its record types and a parser implementing `FeedParser<T>`.
2. Add the parser to the `permits` list of `FeedParser`, and export the package in `module-info.java`.
3. Add fixtures, tests and a live test.
4. Wire it into the command line, and document it in `README.md` and `DATA_SOURCES.md`.

## Pull requests

Keep them small and focused. Use [Conventional Commits](https://www.conventionalcommits.org/)
(`feat(quakes): ...`, `fix(cli): ...`), and add a line to `CHANGELOG.md` for user-visible changes.
