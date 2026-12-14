# AGENTS.md

Guidance for AI coding agents and human contributors working in this repository.

## Project

Secure, zero-dependency Java 21 parsers for open-data XML feeds (FDA medicine labels, NWS weather alerts, USGS earthquakes, aviation METAR), plus a small CLI. Maven project, JPMS module `io.github.ninadgawad.xmlconsumer`. The only dependencies are test-scoped (JUnit, AssertJ). Do not add runtime dependencies.

## Commands

Use the Maven wrapper (`./mvnw`, or `mvnw.cmd` on Windows).

- Build and test: `./mvnw verify`. This also runs JaCoCo (at least 80% line coverage on the `label`, `alerts`, `quakes` and `metar` packages) and the Spotless format check.
- Tests only: `./mvnw test`
- Single test: `./mvnw test -Dtest=QuakeParserTest` (or `-Dtest=QuakeParserTest#methodName`)
- Live-network tests (tagged `live`, excluded by default): `./mvnw test -Plive`
- Auto-format: `./mvnw spotless:apply` (google-java-format, 2-space indent, 100 columns, see `.editorconfig`)
- Run the CLI: `java -jar target/xml-consumer-0.1.0.jar help` (commands: `medicine`, `alerts`, `quakes`, `metar`, `all`, `bench`)

The compiler runs with `-Xlint:all -Werror`, so any warning fails the build.

## Architecture

- **`FeedParser<T>`** (root package) is a sealed interface. Its `permits` list names every parser: `AlertParser`, `LabelParser`, `LabelListingParser`, `MetarParser`, `QuakeParser`. To add a feed, create a package with a record type and a parser, then extend `permits`, the `module-info.java` exports, and the CLI. Parsers are stateless and thread-safe, push records to a `Consumer` sink (streaming), and never close the caller's stream. Errors are `FeedParseException`, `FeedValidationException` or `FeedFetchException`, all under `XmlConsumerException`.
- **`security.XmlSecurity`** is the single factory for all XML parsers (DOM, SAX, StAX, XPath, schema validation). It rejects DOCTYPEs and external entities (XXE, billion laughs). Never create a `DocumentBuilderFactory`, `XMLInputFactory` or similar directly in a parser. `XmlSecurity.validate` deliberately reads through the hardened SAX parser.
- **Parsing styles differ on purpose:** DOM/XPath for labels (`label.Dom`), StAX for large feeds, SAX elsewhere. The `bench` command compares DOM and StAX on a month of earthquakes. `quakes.QuakeSchema` provides optional XSD validation (`--validate`).
- **`http.XmlSource`** downloads to disk before parsing. This keeps network errors apart from parse errors and lets large documents stream. It has a 512 MB cap, gzip support and a daily file cache in `~/.cache/xml-consumer`. `TokenBucket` rate-limits requests, `LimitedInputStream` enforces size limits, and a `Clock` is injected so cache and time behaviour are testable.
- **`cli` package:** `Main` (exit codes: 0 ok, 1 usage, 2 network/feed, 3 parse/validation) calls `ArgumentParser`, which produces sealed `Command` records executed by `Runner`. Supporting classes: `Endpoints` (URLs), `Views` (record to table rows), `TopN` (bounded top-N sink), `Benchmark`. Output formats (table, csv, json) live in `output.Format` and `JsonWriter`.

## Testing

- Tests run offline. Fixtures are in `src/test/resources/fixtures/*.xml`, loaded through `Fixtures`.
- HTTP behaviour is tested against the JDK's `jdk.httpserver`, enabled through `--add-modules` and `--add-reads` flags in the pom for both test compilation and surefire. It is not needed at runtime.
- `security/XmlSecurityTest`, `Payloads` and `ParserSecurityAssertions` run attack payloads against the parsers. Cover any new parser there.
