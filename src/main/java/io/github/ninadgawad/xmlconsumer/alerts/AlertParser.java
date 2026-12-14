package io.github.ninadgawad.xmlconsumer.alerts;

import io.github.ninadgawad.xmlconsumer.FeedParseException;
import io.github.ninadgawad.xmlconsumer.FeedParser;
import io.github.ninadgawad.xmlconsumer.security.XmlSecurity;
import java.io.InputStream;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

/**
 * Reads the Atom feed of active alerts.
 *
 * <p>The cursor API pulls one event at a time and allocates very little, which suits a long list of
 * similar entries. One quirk of this feed: the {@code valueName} and {@code value} children of CAP
 * geocodes and parameters are in the Atom namespace, so they are matched by local name only.
 */
public final class AlertParser implements FeedParser<WeatherAlert> {

  private static final String ATOM = "http://www.w3.org/2005/Atom";
  private static final String CAP = "urn:oasis:names:tc:emergency:cap:1.2";
  private static final Set<String> ATOM_FIELDS = Set.of("id", "title", "summary");
  private static final Set<String> CAP_FIELDS =
      Set.of(
          "event", "status", "severity", "urgency", "effective", "expires", "areaDesc", "polygon");

  @Override
  public void parse(InputStream in, Consumer<? super WeatherAlert> sink) {
    try {
      var reader = XmlSecurity.streamReader(in);
      try {
        reader.nextTag();
        if (!is(reader, ATOM, "feed")) {
          throw new FeedParseException("Not an alert feed: the root element is not an Atom feed");
        }
        while (reader.hasNext()) {
          if (reader.next() == XMLStreamConstants.START_ELEMENT && is(reader, ATOM, "entry")) {
            sink.accept(entry(reader));
          }
        }
      } finally {
        reader.close();
      }
    } catch (XMLStreamException e) {
      throw new FeedParseException("Malformed alert feed: " + e.getMessage(), e);
    }
  }

  /** Reads one entry; the cursor starts on its opening tag and ends on its closing tag. */
  private static WeatherAlert entry(XMLStreamReader reader) throws XMLStreamException {
    var text = new LinkedHashMap<String, String>();
    var geocodes = new LinkedHashMap<String, List<String>>();
    var parameters = new LinkedHashMap<String, List<String>>();

    while (reader.nextTag() == XMLStreamConstants.START_ELEMENT) {
      String namespace = reader.getNamespaceURI();
      String name = reader.getLocalName();
      switch (name) {
        case "geocode" -> namedValue(reader, geocodes);
        case "parameter" -> namedValue(reader, parameters);
        case String n
            when ATOM.equals(namespace) && ATOM_FIELDS.contains(n)
                || CAP.equals(namespace) && CAP_FIELDS.contains(n) ->
            text.put(n, reader.getElementText().strip());
        default -> skip(reader);
      }
    }

    return new WeatherAlert(
        text.getOrDefault("id", ""),
        text.getOrDefault("event", ""),
        text.getOrDefault("title", ""),
        text.getOrDefault("summary", ""),
        text.getOrDefault("status", ""),
        constant(WeatherAlert.Severity.class, text.get("severity"), WeatherAlert.Severity.UNKNOWN),
        constant(WeatherAlert.Urgency.class, text.get("urgency"), WeatherAlert.Urgency.UNKNOWN),
        time(text.get("effective")),
        time(text.get("expires")),
        text.getOrDefault("areaDesc", ""),
        polygon(text.getOrDefault("polygon", "")),
        Collections.unmodifiableSequencedMap(geocodes),
        Collections.unmodifiableSequencedMap(parameters));
  }

  private static void namedValue(XMLStreamReader reader, LinkedHashMap<String, List<String>> into)
      throws XMLStreamException {
    String key = "";
    var values = new ArrayList<String>();
    while (reader.nextTag() == XMLStreamConstants.START_ELEMENT) {
      switch (reader.getLocalName()) {
        case "valueName" -> key = reader.getElementText().strip();
        case "value" -> values.add(reader.getElementText().strip());
        default -> skip(reader);
      }
    }
    into.computeIfAbsent(key, k -> new ArrayList<>()).addAll(values);
  }

  /** Consumes the current element and everything inside it. */
  private static void skip(XMLStreamReader reader) throws XMLStreamException {
    for (int depth = 1; depth > 0; ) {
      switch (reader.next()) {
        case XMLStreamConstants.START_ELEMENT -> depth++;
        case XMLStreamConstants.END_ELEMENT -> depth--;
        default -> {}
      }
    }
  }

  private static boolean is(XMLStreamReader reader, String namespace, String name) {
    return namespace.equals(reader.getNamespaceURI()) && name.equals(reader.getLocalName());
  }

  /** Feeds may grow new values, so an unrecognised one is not an error. */
  private static <E extends Enum<E>> E constant(Class<E> type, String value, E fallback) {
    if (value == null) {
      return fallback;
    }
    String name = value.toUpperCase(Locale.ROOT);
    return Arrays.stream(type.getEnumConstants())
        .filter(c -> c.name().equals(name))
        .findFirst()
        .orElse(fallback);
  }

  private static Optional<OffsetDateTime> time(String value) {
    if (value == null || value.isEmpty()) {
      return Optional.empty();
    }
    try {
      return Optional.of(OffsetDateTime.parse(value));
    } catch (DateTimeParseException e) {
      throw new FeedParseException("Alert has an invalid timestamp: " + value, e);
    }
  }

  /** Parses the CAP form of a polygon: {@code "lat,lon lat,lon ..."}. */
  private static List<WeatherAlert.Coordinate> polygon(String value) {
    if (value.isEmpty()) {
      return List.of();
    }
    return Arrays.stream(value.split("\\s+")).map(AlertParser::coordinate).toList();
  }

  private static WeatherAlert.Coordinate coordinate(String pair) {
    int comma = pair.indexOf(',');
    try {
      return new WeatherAlert.Coordinate(
          Double.parseDouble(pair.substring(0, Math.max(comma, 0))),
          Double.parseDouble(pair.substring(comma + 1)));
    } catch (NumberFormatException e) {
      throw new FeedParseException("Alert has an invalid polygon point: " + pair, e);
    }
  }
}
