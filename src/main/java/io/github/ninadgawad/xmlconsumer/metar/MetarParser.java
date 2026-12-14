package io.github.ninadgawad.xmlconsumer.metar;

import io.github.ninadgawad.xmlconsumer.FeedParseException;
import io.github.ninadgawad.xmlconsumer.FeedParser;
import io.github.ninadgawad.xmlconsumer.security.XmlSecurity;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Consumer;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/**
 * Reads the Aviation Weather Center's METAR response.
 *
 * <p>The reports are flat, regular records, so a SAX handler that collects the children of each
 * {@code <METAR>} is all it takes. SAX pushes events and keeps nothing on its own.
 */
public final class MetarParser implements FeedParser<Metar> {

  @Override
  public void parse(InputStream in, Consumer<? super Metar> sink) {
    try {
      XmlSecurity.saxParser().parse(in, new Handler(sink));
    } catch (SAXException | IOException e) {
      throw new FeedParseException("Malformed METAR response: " + e.getMessage(), e);
    }
  }

  private static final class Handler extends DefaultHandler {

    private final Consumer<? super Metar> sink;
    private final StringBuilder text = new StringBuilder();
    private final Map<String, String> fields = new HashMap<>();
    private final List<Metar.CloudLayer> clouds = new ArrayList<>();
    private boolean rootSeen;
    private boolean inReport;

    Handler(Consumer<? super Metar> sink) {
      this.sink = sink;
    }

    @Override
    public void startElement(String uri, String localName, String qName, Attributes attributes) {
      if (!rootSeen) {
        rootSeen = true;
        if (!localName.equals("response")) {
          throw new FeedParseException("Not a METAR response: the root element is " + qName);
        }
      }
      text.setLength(0);
      switch (localName) {
        case "METAR" -> {
          inReport = true;
          fields.clear();
          clouds.clear();
        }
        case "sky_condition" ->
            clouds.add(
                new Metar.CloudLayer(
                    Optional.ofNullable(attributes.getValue("sky_cover")).orElse(""),
                    integer(attributes.getValue("cloud_base_ft_agl"))));
        default -> {}
      }
    }

    @Override
    public void characters(char[] chars, int start, int length) {
      text.append(chars, start, length);
    }

    @Override
    public void endElement(String uri, String localName, String qName) {
      String value = text.toString().strip();
      text.setLength(0);
      if (localName.equals("METAR")) {
        sink.accept(report());
        inReport = false;
      } else if (localName.equals("error") && !value.isEmpty()) {
        throw new FeedParseException("The weather service reported: " + value);
      } else if (inReport && !value.isEmpty()) {
        fields.put(localName, value);
      }
    }

    private Metar report() {
      String station = fields.getOrDefault("station_id", "");
      String observed = fields.getOrDefault("observation_time", "");
      try {
        return new Metar(
            station,
            Instant.parse(observed),
            decimal("temp_c"),
            decimal("dewpoint_c"),
            windDirection(fields.get("wind_dir_degrees")),
            integer(fields.get("wind_speed_kt")),
            integer(fields.get("wind_gust_kt")),
            visibility(fields.get("visibility_statute_mi")),
            decimal("altim_in_hg"),
            category(fields.getOrDefault("flight_category", "")),
            Optional.ofNullable(fields.get("wx_string")),
            clouds,
            fields.getOrDefault("raw_text", ""));
      } catch (DateTimeParseException | NumberFormatException e) {
        throw new FeedParseException(
            "Report for station '" + station + "' is invalid: " + e.getMessage(), e);
      }
    }

    private Optional<BigDecimal> decimal(String field) {
      return Optional.ofNullable(fields.get(field)).map(Handler::number);
    }

    /** Parses a plain decimal; the pattern stops absurd exponents from reaching formatting code. */
    private static BigDecimal number(String value) {
      if (!value.matches("-?\\d{1,9}(\\.\\d{1,9})?")) {
        throw new NumberFormatException("not a number: " + value);
      }
      return new BigDecimal(value);
    }

    private static OptionalInt integer(String value) {
      if (value == null || value.isEmpty()) {
        return OptionalInt.empty();
      }
      try {
        return OptionalInt.of(Integer.parseInt(value));
      } catch (NumberFormatException e) {
        throw new FeedParseException("Not a whole number: " + value, e);
      }
    }

    private static Optional<Metar.WindDirection> windDirection(String value) {
      return Optional.ofNullable(value)
          .map(v ->
              v.equals("VRB")
                  ? new Metar.WindDirection.Variable()
                  : new Metar.WindDirection.Degrees(Integer.parseInt(v)));
    }

    private static Optional<Metar.Visibility> visibility(String value) {
      return Optional.ofNullable(value)
          .map(v -> {
            boolean orMore = v.endsWith("+");
            return new Metar.Visibility(
                number(orMore ? v.substring(0, v.length() - 1) : v), orMore);
          });
    }

    private static Metar.FlightCategory category(String value) {
      return switch (value) {
        case "VFR" -> Metar.FlightCategory.VFR;
        case "MVFR" -> Metar.FlightCategory.MVFR;
        case "IFR" -> Metar.FlightCategory.IFR;
        case "LIFR" -> Metar.FlightCategory.LIFR;
        default -> Metar.FlightCategory.UNKNOWN;
      };
    }
  }
}
