package io.github.ninadgawad.xmlconsumer.quakes;

import static io.github.ninadgawad.xmlconsumer.security.Payloads.stream;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.ninadgawad.xmlconsumer.FeedParseException;
import io.github.ninadgawad.xmlconsumer.FeedValidationException;
import io.github.ninadgawad.xmlconsumer.Fixtures;
import io.github.ninadgawad.xmlconsumer.ParserSecurityAssertions;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class QuakeParserTest {

  private static final String ROOT =
      "<q:quakeml xmlns:q='http://quakeml.org/xmlns/quakeml/1.2'"
          + " xmlns='http://quakeml.org/xmlns/bed/1.2'><eventParameters publicID='x'>";
  private static final String END = "</eventParameters></q:quakeml>";

  private final List<Quake> quakes = Fixtures.parse(new QuakeParser(), "quakes.xml");

  @Test
  void readsRealEvents() {
    assertThat(quakes).hasSize(4);
    Quake first = quakes.getFirst();
    assertThat(first.id()).startsWith("quakeml:earthquake.usgs.gov/");
    assertThat(first.place()).isNotEmpty();
    assertThat(first.latitude()).isBetween(-90.0, 90.0);
    assertThat(first.depthKm()).isPresent();
    assertThat(first.depthKm().getAsDouble()).isBetween(-10.0, 800.0);
    assertThat(first.magnitude()).isPresent();
    assertThat(quakes).extracting(Quake::type).contains("earthquake", "quarry blast");
  }

  @Test
  void allowsAnEventWithoutAMagnitude() {
    assertThat(quakes.get(2).magnitude()).isEmpty();
  }

  @Test
  void usesThePreferredOriginAndSkipsEventsWithoutOne() {
    String xml =
        ROOT
            + "<event publicID='a'><preferredOriginID>o2</preferredOriginID>"
            + origin("o1", "1.0")
            + origin("o2", "2.0")
            + "</event><event publicID='b'/>"
            + END;

    var parsed = new QuakeParser().parse(stream(xml)).toList();

    assertThat(parsed).singleElement().satisfies(q -> assertThat(q.latitude()).isEqualTo(2.0));
    assertThat(parsed.getFirst().depthKm()).isEmpty();
  }

  private static String origin(String id, String latitude) {
    return "<origin publicID='"
        + id
        + "'><time><value>2026-01-01T00:00:00Z</value></time><latitude><value>"
        + latitude
        + "</value></latitude><longitude><value>0</value></longitude></origin>";
  }

  @Test
  void rejectsBadDocuments() {
    var parser = new QuakeParser();

    assertThatThrownBy(() -> parser.parse(stream("<r/>"))).isInstanceOf(FeedParseException.class);
    assertThatThrownBy(() -> parser.parse(stream(ROOT))).isInstanceOf(FeedParseException.class);
    assertThatThrownBy(
            () -> parser.parse(stream(ROOT + "<event>" + origin("o", "north") + "</event>" + END)))
        .isInstanceOf(FeedParseException.class);
    assertThatThrownBy(
            () -> parser.parse(stream(ROOT + "<event><origin publicID='o'/></event>" + END)))
        .isInstanceOf(FeedParseException.class)
        .hasMessageContaining("time/value");
  }

  @Test
  void validatesAgainstASchema() {
    // A stand-in pair with the same import relationship as the real QuakeML schemas.
    String bed =
        "<xs:schema xmlns:xs='http://www.w3.org/2001/XMLSchema' targetNamespace='urn:bed'>"
            + "<xs:element name='count' type='xs:int'/></xs:schema>";
    String root =
        "<xs:schema xmlns:xs='http://www.w3.org/2001/XMLSchema' xmlns:b='urn:bed'>"
            + "<xs:import namespace='urn:bed' schemaLocation='bed.xsd'/>"
            + "<xs:element name='r'><xs:complexType><xs:sequence>"
            + "<xs:element ref='b:count'/></xs:sequence></xs:complexType></xs:element></xs:schema>";
    var schema = QuakeSchema.compile(stream(bed), stream(root));

    assertThatCode(() -> schema.validate(stream("<r><count xmlns='urn:bed'>1</count></r>")))
        .doesNotThrowAnyException();
    assertThatThrownBy(() -> schema.validate(stream("<r><count xmlns='urn:bed'>x</count></r>")))
        .isInstanceOf(FeedValidationException.class)
        .hasMessageContaining("line 1");
    assertThatThrownBy(() -> schema.validate(stream("<!DOCTYPE r><r/>")))
        .isInstanceOf(FeedValidationException.class);
    assertThatThrownBy(() -> QuakeSchema.compile(stream("<r/>"), stream("<r/>")))
        .isInstanceOf(FeedParseException.class);
  }

  @Test
  void rejectsHostileDocuments(@TempDir Path temp) throws IOException {
    ParserSecurityAssertions.assertRejectsAttacks(
        new QuakeParser(), temp, ROOT + "<event publicID='e'><type>", "</type></event>" + END);
  }
}
