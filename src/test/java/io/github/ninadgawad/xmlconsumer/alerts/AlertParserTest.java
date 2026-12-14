package io.github.ninadgawad.xmlconsumer.alerts;

import static io.github.ninadgawad.xmlconsumer.security.Payloads.stream;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.ninadgawad.xmlconsumer.FeedParseException;
import io.github.ninadgawad.xmlconsumer.Fixtures;
import io.github.ninadgawad.xmlconsumer.ParserSecurityAssertions;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AlertParserTest {

  private static final String FEED =
      "<feed xmlns='http://www.w3.org/2005/Atom' xmlns:cap='urn:oasis:names:tc:emergency:cap:1.2'>";

  private final List<WeatherAlert> alerts = Fixtures.parse(new AlertParser(), "alerts.xml");

  @Test
  void readsARealEntry() {
    WeatherAlert alert = alerts.getFirst();

    assertThat(alerts).hasSize(3);
    assertThat(alert.id()).startsWith("https://api.weather.gov/alerts/");
    assertThat(alert.status()).isEqualTo("Actual");
    assertThat(alert.effective()).isPresent();
    assertThat(alert.expires()).isPresent();
    assertThat(alert.polygon()).hasSizeGreaterThan(2);
    assertThat(alert.polygon().getFirst().latitude()).isBetween(-90.0, 90.0);
    assertThat(alert.geocodes()).containsKey("UGC");
    assertThat(alert.parameters()).isNotEmpty();
  }

  @Test
  void toleratesEmptyAndUnknownValues() {
    WeatherAlert edge = alerts.getLast();

    assertThat(edge.headline()).isEmpty();
    assertThat(edge.description()).isEmpty();
    assertThat(edge.area()).isEmpty();
    assertThat(edge.polygon()).isEmpty();
    assertThat(edge.expires()).isEmpty();
    assertThat(edge.severity()).isEqualTo(WeatherAlert.Severity.UNKNOWN);
    assertThat(edge.urgency()).isEqualTo(WeatherAlert.Urgency.UNKNOWN);
    assertThat(edge.geocodes().get("UGC")).containsExactly("XXZ001", "XXZ002");
    assertThat(edge.parameters().get("EmptyParameter")).containsExactly("");
  }

  @Test
  void rejectsWhatIsNotAnAlertFeed() {
    var parser = new AlertParser();

    assertThatThrownBy(() -> parser.parse(stream("<r/>"))).isInstanceOf(FeedParseException.class);
    assertThatThrownBy(() -> parser.parse(stream(FEED + "<entry>")))
        .isInstanceOf(FeedParseException.class);
    assertThatThrownBy(() ->
            parser.parse(stream(FEED + "<entry><cap:polygon>north</cap:polygon></entry></feed>")))
        .isInstanceOf(FeedParseException.class);
    assertThatThrownBy(() ->
            parser.parse(stream(FEED + "<entry><cap:expires>soon</cap:expires></entry></feed>")))
        .isInstanceOf(FeedParseException.class);
  }

  @Test
  void rejectsHostileDocuments(@TempDir Path temp) throws IOException {
    ParserSecurityAssertions.assertRejectsAttacks(
        new AlertParser(), temp, FEED + "<entry><title>", "</title></entry></feed>");
  }
}
