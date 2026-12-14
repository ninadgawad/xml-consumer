# Changelog

All notable changes to this project are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the project uses
[Semantic Versioning](https://semver.org/).

## [Unreleased]

### Changed

- **Breaking:** the `drug` command is now `medicine`.

## [0.1.0] - 2026-12-13

### Added

- Parsers for DailyMed drug labels (DOM and XPath), National Weather Service alerts (StAX cursor),
  USGS earthquakes (StAX events, optional XSD validation) and aviation METAR reports (SAX).
- `XmlSecurity`, one hardened factory for every XML parser.
- HTTP fetching with timeouts, gzip, a size limit, rate limiting and a disk cache.
- Command line with `drug`, `alerts`, `quakes`, `metar`, `all` and `bench`, writing tables, CSV
  or JSON.

[Unreleased]: https://github.com/ninadgawad/xml-consumer/compare/v0.1.0...HEAD
[0.1.0]: https://github.com/ninadgawad/xml-consumer/releases/tag/v0.1.0
