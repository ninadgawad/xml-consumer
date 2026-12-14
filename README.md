# xml-consumer

[![CI](https://github.io/github/ninadgawad/xml-consumer/actions/workflows/ci.yml/badge.svg)](https://github.io/github/ninadgawad/xml-consumer/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
![Java 21](https://img.shields.io/badge/Java-21-orange.svg)

A Java 21 library and command line that turns real open-data XML feeds into typed records, with no
runtime dependencies. Each feed uses a different XML processing technique, so the code doubles as a
reference for reading XML securely with nothing but the JDK.

## The four feeds

| Command | Feed | Technique | Also shows |
|---|---|---|---|
| `medicine` | [DailyMed medicine labels](https://dailymed.nlm.nih.gov/) (US National Library of Medicine) | DOM + XPath | custom `NamespaceContext` for HL7 v3, data held in attributes |
| `alerts` | [Active weather alerts](https://www.weather.gov/documentation/services-web-api) (National Weather Service) | StAX cursor, `XMLStreamReader` | Atom mixed with CAP 1.2, open-ended named parameters |
| `quakes` | [Earthquakes](https://earthquake.usgs.gov/earthquakes/feed/v1.0/quakeml.php) (US Geological Survey) | Streaming StAX, `XMLEventReader` | constant memory on large files, optional XSD validation |
| `metar` | [Airport weather reports](https://aviationweather.gov/data/api/) (Aviation Weather Center) | SAX, `DefaultHandler` | optional and empty fields, sealed result types |

See [DATA_SOURCES.md](DATA_SOURCES.md) for terms of use. **Not for medical, safety or operational
decisions.**

## Quick start

You need JDK 21 or newer.

```bash
git clone https://github.io/github/ninadgawad/xml-consumer.git
cd xml-consumer
./mvnw package
java -jar target/xml-consumer-0.1.0.jar all
```

In the examples below, `xml-consumer` stands for `java -jar target/xml-consumer-0.1.0.jar`.

## Command line

```text
xml-consumer medicine --name <medicine> | --setid <uuid> | --file <label.xml>   [--top n]
xml-consumer alerts   [--area CA] [--severity extreme|severe|moderate|minor] [--top n] [--file f]
xml-consumer quakes   [--window hour|day|week|month] [--min-magnitude m] [--validate] [--top n] [--file f]
xml-consumer metar    --station KJFK,KSFO [--hours n] | --file <metar.xml>
xml-consumer all
xml-consumer bench    [--file f]
```

Every command accepts `--format table|csv|json`, `--no-cache` and `--verbose`. Exit codes: `0` ok,
`1` usage error, `2` network or feed error, `3` parse or validation error.

Responses are cached under `~/.cache/xml-consumer`, for 5 minutes (live data) to 24 hours (labels).
Set `XML_CONSUMER_CONTACT` (for example `"Jane Doe jane@example.com"`) to add a contact to the
`User-Agent`, as the National Weather Service suggests.

### Examples

Output from the live feeds on 13 December 2026, shortened.

```text
$ xml-consumer all
feed             records  highlight
---------------  -------  ---------------------------------------------------------
alerts           633      severe 103, moderate 280, minor 249, unknown 1
quakes (24h)     222      strongest M5.4 79 km ENE of Dingxi, China
metar            4        KDEN VFR, KJFK VFR, KORD VFR, KSFO VFR
medicine labels  5        newest: DUVYZAT (GIVINOSTAT) SUSPENSION [ITALFARMACO SPA]
```

```text
$ xml-consumer medicine --name ibuprofen --top 3
set_id                                version  published   title
------------------------------------  -------  ----------  ----------------------------------------------------
1b1e1578-3ff5-47a4-a53b-c19512d0f953  3        2026-12-11  IBUPROFEN TABLET, FILM COATED [REMEDYREPACK INC.]
266c8441-f1ac-61f8-e063-6394a90a89c3  2        2026-12-11  IBUPROFEN TABLET [COUPLER LLC]
266d7b87-8b21-3db2-e063-6394a90a4de0  2        2026-12-11  IBUPROFEN TABLET [COUPLER LLC]

$ xml-consumer medicine --setid 1261e506-f078-4f8d-9738-b8c5aa01e7f8
...
product  role      ingredient      unii        strength
-------  --------  --------------  ----------  --------------
DUVYZAT  active    GIVINOSTAT      5P60F84FBH  8.86 mg / 1 mL
DUVYZAT  inactive  POLYSORBATE 20  7T1F30V5YH
DUVYZAT  inactive  GLYCERIN        PDC6A3C0OX
```

```text
$ xml-consumer alerts --severity severe --top 3
severity  urgency    event          expires                 area
--------  ---------  -------------  ----------------------  ---------------------------------------------------------
severe    immediate  Flood Warning  2026-12-13T23:00-05:00  Brevard, FL
severe    immediate  Storm Warning  2026-12-14T08:30-09:00  Gulf of Alaska South of 57 Degrees North and East of 144 W
severe    immediate  Flood Warning  2026-12-14T06:30-06:00  Jackson, AR; Woodruff, AR
```

```text
$ xml-consumer quakes --window week --min-magnitude 4.5 --validate --top 3
Valid against the QuakeML 1.2 schema.
time                      magnitude  scale  depth_km  latitude  longitude  type        place
------------------------  ---------  -----  --------  --------  ---------  ----------  ----------------------------------
2026-12-09T14:49:05.132Z  5.9        mww    10.0      -48.8764  123.7123   earthquake  western Indian-Antarctic Ridge
2026-12-13T21:13:21.074Z  5.4        mww    10.0      35.8989   105.4051   earthquake  79 km ENE of Dingxi, China
2026-12-13T19:45:44.514Z  5.4        mww    10.0      51.7446   176.6626   earthquake  266 km ESE of Attu Station, Alaska
```

```text
$ xml-consumer metar --station KJFK,KSFO,EGLL,VABB
station  observed              category  temp_c  dewpoint_c  wind         visibility_mi  clouds                weather
-------  --------------------  --------  ------  ----------  -----------  -------------  --------------------  -------
EGLL     2026-12-14T01:50:00Z  VFR       8       6           220 at 7 kt  6+             BKN 3700
KJFK     2026-12-14T01:51:00Z  VFR       10      8.3         190 at 7 kt  10+            SCT 12000, BKN 25000
KSFO     2026-12-14T01:56:00Z  VFR       12.2    0           290 at 6 kt  10+            FEW 20000
VABB     2026-12-14T02:00:00Z  IFR       23      14          030 at 4 kt  1.3            CLR                   HZ
```

## Library use

```java
var parser = new QuakeParser();
try (InputStream in = Files.newInputStream(Path.of("all_month.quakeml"))) {
  // The callback form streams: only the current event is held in memory.
  parser.parse(in, quake -> System.out.println(quake.place()));
}
```

`FeedParser.parse(InputStream)` also returns a `Stream`, which reads the whole document first. The
project is not published to Maven Central; build it with `./mvnw install`
(`io.github.ninadgawad:xml-consumer:0.1.0`).

## XML security in Java

Java's XML parsers will by default accept a `DOCTYPE`, which allows:

- **XXE:** an external entity that reads local files or calls internal URLs.
- **Entity expansion** ("billion laughs"): a tiny document that expands to gigabytes.

[`XmlSecurity`](src/main/java/io/github/ninadgawad/xmlconsumer/security/XmlSecurity.java) is the only
class allowed to create a parser.

| API | Hardening |
|---|---|
| DOM, SAX | secure processing, `disallow-doctype-decl`, external entities off, XInclude off, no external DTD or schema access |
| StAX | `SUPPORT_DTD` and external entities off, and a `DOCTYPE` event is an error |
| XPath | secure processing, only used on documents from the hardened DOM builder |
| Schema | `DOCTYPE` rejected, `ACCESS_EXTERNAL_DTD` and `ACCESS_EXTERNAL_SCHEMA` set to `""` |

Two details that are easy to miss:

- **A `Validator` given a stream builds its own parser**, which accepts a `DOCTYPE` even when the
  `SchemaFactory` forbids it. `XmlSecurity.validate` feeds it through the hardened SAX parser.
- **Switching StAX DTD support off does not reject a `DOCTYPE`** by itself, so the readers check for
  one.

Tests run XXE and billion-laughs payloads against every parser, and fail the build if another class
creates a parser factory. Elsewhere, downloads are size-limited, control characters are removed from
terminal tables, and CSV cells that look like spreadsheet formulas are defused.

## Benchmark: DOM vs StAX

`xml-consumer bench` parses a month of earthquakes both ways, each run in a fresh JVM. On a 26.3 MB
file with 10,659 events (Temurin 21.0.12, Windows 11, serial GC, median of 3 runs):

| Parser | Time | Peak heap with `-Xmx2g` | Smallest `-Xmx` that works |
|---|---|---|---|
| DOM | 649 ms | 247 MB | 256 MB |
| StAX | 1016 ms | 136 MB | 16 MB |

StAX needs a sixteenth of the memory, and its need does not grow with the file. It was not faster
here: the StAX run also builds a record for every event, while the DOM run only builds the tree.
Peak heap includes garbage not yet collected, so the last column is the better measure of need. Heap
sizes were tried in powers of two.

## Project layout

```text
io.github.ninadgawad.xmlconsumer      FeedParser (sealed) and the exception hierarchy
  .security                     XmlSecurity
  .http                         XmlSource, cache, rate limiter
  .label  .alerts  .quakes  .metar     one package per feed
  .output  .cli                 table, CSV, JSON and the command line
```

## Roadmap

- Read the narrative sections of medicine labels, not only the structured product data.
- Parse TAF forecasts, and the IWXXM form of aviation weather.
- Read individual CAP 1.2 alert messages.
- An optional module showing JAXB / Jakarta XML Binding.
- Prune old cache entries.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md), the [Code of Conduct](CODE_OF_CONDUCT.md) and the
[security policy](SECURITY.md). Changes are listed in [CHANGELOG.md](CHANGELOG.md).

## License

[MIT](LICENSE)
