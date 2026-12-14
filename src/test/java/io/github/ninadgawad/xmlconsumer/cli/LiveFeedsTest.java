package io.github.ninadgawad.xmlconsumer.cli;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.ninadgawad.xmlconsumer.FeedParser;
import io.github.ninadgawad.xmlconsumer.alerts.AlertParser;
import io.github.ninadgawad.xmlconsumer.http.TokenBucket;
import io.github.ninadgawad.xmlconsumer.http.XmlSource;
import io.github.ninadgawad.xmlconsumer.label.LabelListingParser;
import io.github.ninadgawad.xmlconsumer.label.LabelParser;
import io.github.ninadgawad.xmlconsumer.metar.MetarParser;
import io.github.ninadgawad.xmlconsumer.quakes.QuakeParser;
import io.github.ninadgawad.xmlconsumer.quakes.QuakeSchema;
import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Reads the real feeds, so that upstream format changes are noticed early. Needs the network. */
@Tag("live")
class LiveFeedsTest {

  private static final XmlSource SOURCE =
      new XmlSource(
          new XmlSource.Options(
              "xml-consumer-live-tests (+https://github.io/github/ninadgawad/xml-consumer)",
              Optional.empty(),
              Duration.ofMinutes(3),
              new TokenBucket(2, 2),
              Clock.systemUTC()));

  @AfterAll
  static void close() {
    SOURCE.close();
  }

  private static InputStream open(Endpoints.Endpoint endpoint) {
    return SOURCE.open(endpoint.uri(), endpoint.maxAge());
  }

  private static <T> List<T> parse(FeedParser<T> parser, Endpoints.Endpoint endpoint)
      throws IOException {
    try (var in = open(endpoint)) {
      return parser.parse(in).toList();
    }
  }

  @Test
  void labelSearchAndLabel() throws IOException {
    var listings = parse(new LabelListingParser(), Endpoints.medicineSearch(Optional.empty(), 5));
    assertThat(listings).hasSize(5);

    var label = parse(new LabelParser(), Endpoints.medicineLabel(listings.getFirst().setId()));
    assertThat(label)
        .singleElement()
        .satisfies(l -> {
          assertThat(l.title()).isNotEmpty();
          assertThat(l.labeler()).isNotEmpty();
          assertThat(l.products()).isNotEmpty();
        });
  }

  @Test
  void weatherAlerts() throws IOException {
    // There may be no active alert, so only the entries that exist are checked.
    assertThat(parse(new AlertParser(), Endpoints.alerts(Optional.empty())))
        .allSatisfy(alert -> {
          assertThat(alert.id()).isNotEmpty();
          assertThat(alert.event()).isNotEmpty();
        });
  }

  @Test
  void earthquakesMatchTheSchema() throws IOException {
    var endpoint = Endpoints.quakes(Command.Window.DAY);
    try (var bed = SOURCE.open(QuakeSchema.BED_URL, Duration.ZERO);
        var root = SOURCE.open(QuakeSchema.ROOT_URL, Duration.ZERO);
        var in = open(endpoint)) {
      QuakeSchema.compile(bed, root).validate(in);
    }

    assertThat(parse(new QuakeParser(), endpoint)).isNotEmpty();
  }

  @Test
  void aviationWeather() throws IOException {
    var endpoint = Endpoints.metar(List.of("KJFK", "EGLL"), OptionalInt.empty());

    assertThat(parse(new MetarParser(), endpoint))
        .extracting(metar -> metar.station())
        .containsExactlyInAnyOrder("KJFK", "EGLL");
  }
}
