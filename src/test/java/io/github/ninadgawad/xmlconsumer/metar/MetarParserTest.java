package io.github.ninadgawad.xmlconsumer.metar;

import static io.github.ninadgawad.xmlconsumer.security.Payloads.stream;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.ninadgawad.xmlconsumer.FeedParseException;
import io.github.ninadgawad.xmlconsumer.Fixtures;
import io.github.ninadgawad.xmlconsumer.ParserSecurityAssertions;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MetarParserTest {

  private final List<Metar> reports = Fixtures.parse(new MetarParser(), "metar.xml");

  @Test
  void readsARealReport() {
    Metar anchorage = reports.getFirst();

    assertThat(anchorage.station()).isEqualTo("PANC");
    assertThat(anchorage.temperatureC()).contains(new BigDecimal("-1.7"));
    assertThat(anchorage.windDirection()).contains(new Metar.WindDirection.Degrees(20));
    assertThat(anchorage.flightCategory()).isEqualTo(Metar.FlightCategory.LIFR);
    assertThat(anchorage.weather()).contains("FZFG");
    assertThat(anchorage.clouds()).isNotEmpty();
  }

  @Test
  void readsOpenEndedVisibilityAndSeveralCloudLayers() {
    Metar denver = reports.get(1);

    assertThat(denver.visibility()).contains(new Metar.Visibility(new BigDecimal("10"), true));
    assertThat(denver.clouds()).extracting(Metar.CloudLayer::cover).containsExactly("BKN", "OVC");
  }

  @Test
  void toleratesMissingAndEmptyValues() {
    Metar sparse = reports.getLast();

    assertThat(sparse.temperatureC()).isEmpty();
    assertThat(sparse.dewpointC()).isEmpty();
    assertThat(sparse.visibility()).isEmpty();
    assertThat(sparse.windDirection()).contains(new Metar.WindDirection.Variable());
    assertThat(sparse.windGustKt()).hasValue(15);
    assertThat(sparse.clouds().getFirst().baseFeet()).isEmpty();
    assertThat(sparse.flightCategory()).isEqualTo(Metar.FlightCategory.UNKNOWN);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "<r/>",
        "<response>",
        "<response><errors><error>bad station</error></errors></response>",
        "<response><data><METAR><observation_time>x</observation_time></METAR></data></response>",
        "<response><data><METAR><wind_speed_kt>fast</wind_speed_kt></METAR></data></response>"
      })
  void rejectsBadDocuments(String xml) {
    assertThatThrownBy(() -> new MetarParser().parse(stream(xml)))
        .isInstanceOf(FeedParseException.class);
  }

  @Test
  void rejectsHostileDocuments(@TempDir Path temp) throws IOException {
    ParserSecurityAssertions.assertRejectsAttacks(
        new MetarParser(),
        temp,
        "<response><data><METAR><raw_text>",
        "</raw_text></METAR></data></response>");
  }
}
