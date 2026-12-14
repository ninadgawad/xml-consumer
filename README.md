# xml-consumer

Secure, zero-dependency Java 21 parsers for open-data XML feeds, with a small command line on top.

| Feed | Source | Format | Parsed with |
|------|--------|--------|-------------|
| Drug labels | [DailyMed](https://dailymed.nlm.nih.gov/) | SPL XML | DOM + XPath |
| Weather alerts | [National Weather Service](https://api.weather.gov/) | Atom / CAP 1.2 | StAX (cursor) |
| Earthquakes | [USGS](https://earthquake.usgs.gov/) | QuakeML | StAX, optional XSD validation |
| Aviation weather | [aviationweather.gov](https://aviationweather.gov/) | METAR XML | SAX |

## Highlights

- **No runtime dependencies.** Only the JDK (`java.xml`, `java.net.http`). JUnit and AssertJ are used for tests only.
- **Hardened by default.** All parsers come from one factory, `XmlSecurity`, which rejects DOCTYPEs and external entities. That blocks XXE, SSRF through entity URLs and "billion laughs" attacks. Every parser is tested against attack payloads.
- **Streaming.** Parsers hand each record to a `Consumer` as soon as it is complete, so large feeds are not held in memory.
- **Polite HTTP client.** Responses are saved to disk before parsing, with gzip support, a 512 MB size cap, a rate limiter and a local cache in `~/.cache/xml-consumer`.
- **Modular.** Ships as a JPMS module, `com.ninadgawad.xmlconsumer`.

## Requirements

- JDK 21 or newer
- Maven 3.9 or newer (the included wrapper, `mvnw`, is enough)

## Build

```sh
./mvnw verify          # compile, test, coverage check, format check
./mvnw package         # build target/xml-consumer-0.1.0.jar
```

On Windows use `mvnw.cmd`.

## Command line

```sh
java -jar target/xml-consumer-0.1.0.jar <command> [options]
```

| Command | Description |
|---------|-------------|
| `drug --name <drug>` \| `--setid <uuid>` \| `--file <label.xml>` `[--top n]` | Search labels, or show the ingredients of one label |
| `alerts [--area CA] [--severity extreme\|severe\|moderate\|minor] [--top n] [--file f]` | Active US weather alerts, most severe first |
| `quakes [--window hour\|day\|week\|month] [--min-magnitude m] [--validate] [--top n] [--file f]` | Strongest recent earthquakes |
| `metar --station KJFK,KSFO [--hours n]` \| `--file <metar.xml>` | Airport weather observations |
| `all` | Fetch every feed and print a summary |
| `bench [--file f]` | Compare DOM and StAX on a month of earthquakes |
| `help`, `version` | |

Options for every command:

- `--format table|csv|json`: output format (default `table`)
- `--no-cache`: always download, ignore the cache
- `--verbose`: print stack traces on failure

Set `XML_CONSUMER_CONTACT` (for example `"Jane Doe jane@example.com"`) to add a contact to the `User-Agent`. Some of these services ask for one.

Exit codes: `0` ok, `1` usage error, `2` network or feed error, `3` parse or validation error.

Examples:

```sh
java -jar target/xml-consumer-0.1.0.jar quakes --window week --min-magnitude 5 --format json
java -jar target/xml-consumer-0.1.0.jar alerts --area CA --severity severe
java -jar target/xml-consumer-0.1.0.jar metar --station KJFK,KSFO --hours 2
```

## Library use

Every parser implements `FeedParser<T>`:

```java
var parser = new QuakeParser();

// Streaming: each record goes to the sink as soon as it is read.
parser.parse(in, quake -> System.out.println(quake));

// Or collect the whole document.
List<Quake> quakes = parser.parse(in).toList();
```

Parsers are stateless and thread-safe, and they never close the stream you give them. Failures are reported as `FeedParseException`, `FeedValidationException` or `FeedFetchException`, all subclasses of `XmlConsumerException`.

## Testing

```sh
./mvnw test                          # offline tests only
./mvnw test -Dtest=QuakeParserTest   # a single class
./mvnw test -Plive                   # also run tests that hit the real services
./mvnw spotless:apply                # fix formatting (google-java-format)
```

Offline tests use the fixtures in `src/test/resources/fixtures` and a local HTTP server. `./mvnw verify` requires at least 80% line coverage on the four feed packages.

## Contributing

See [AGENTS.md](AGENTS.md) for the architecture overview and project conventions. They apply to people and coding agents alike.

## License

[MIT](LICENSE)
