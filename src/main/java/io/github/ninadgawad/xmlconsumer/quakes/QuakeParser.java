package io.github.ninadgawad.xmlconsumer.quakes;

import io.github.ninadgawad.xmlconsumer.FeedParseException;
import io.github.ninadgawad.xmlconsumer.FeedParser;
import io.github.ninadgawad.xmlconsumer.security.XmlSecurity;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Consumer;
import javax.xml.namespace.QName;
import javax.xml.stream.XMLEventReader;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.events.Attribute;
import javax.xml.stream.events.StartElement;
import javax.xml.stream.events.XMLEvent;

/**
 * Streams a QuakeML catalogue one event at a time.
 *
 * <p>A month of earthquakes is tens of megabytes. Only the event being read is held in memory, so
 * the heap needed does not grow with the size of the document.
 */
public final class QuakeParser implements FeedParser<Quake> {

  private static final String QUAKEML = "http://quakeml.org/xmlns/quakeml/1.2";
  private static final String BED = "http://quakeml.org/xmlns/bed/1.2";

  @Override
  public void parse(InputStream in, Consumer<? super Quake> sink) {
    try {
      var reader = XmlSecurity.eventReader(in);
      try {
        if (!reader.nextTag().asStartElement().getName().equals(new QName(QUAKEML, "quakeml"))) {
          throw new FeedParseException("Not a QuakeML document: unexpected root element");
        }
        while (reader.hasNext()) {
          XMLEvent event = reader.nextEvent();
          if (event.isStartElement() && isBed(event.asStartElement(), "event")) {
            event(reader, event.asStartElement()).ifPresent(sink);
          }
        }
      } finally {
        reader.close();
      }
    } catch (XMLStreamException e) {
      throw new FeedParseException("Malformed QuakeML: " + e.getMessage(), e);
    }
  }

  /**
   * Reads one {@code <event>}. An event may list several origins and magnitudes, each with its
   * values stored under a slash-separated path relative to it, such as {@code time/value}.
   */
  private static Optional<Quake> event(XMLEventReader reader, StartElement start)
      throws XMLStreamException {
    var own = new LinkedHashMap<String, String>();
    var origins = new LinkedHashMap<String, Map<String, String>>();
    var magnitudes = new LinkedHashMap<String, Map<String, String>>();

    var path = new ArrayDeque<String>();
    Map<String, String> target = own;
    var text = new StringBuilder();

    while (true) {
      XMLEvent event = reader.nextEvent();
      if (event.isStartElement()) {
        StartElement element = event.asStartElement();
        String name = element.getName().getLocalPart();
        text.setLength(0);
        if (path.isEmpty() && (name.equals("origin") || name.equals("magnitude"))) {
          var values = new LinkedHashMap<String, String>();
          (name.equals("origin") ? origins : magnitudes).put(publicId(element), values);
          target = values;
        }
        path.addLast(name);
      } else if (event.isCharacters()) {
        text.append(event.asCharacters().getData());
      } else if (event.isEndElement()) {
        if (path.isEmpty()) {
          break;
        }
        String value = text.toString().strip();
        if (!value.isEmpty()) {
          target.put(relative(path, target != own), value);
        }
        text.setLength(0);
        path.removeLast();
        if (path.isEmpty()) {
          target = own;
        }
      }
    }
    return quake(publicId(start), own, origins, magnitudes);
  }

  private static String relative(ArrayDeque<String> path, boolean insideChild) {
    return String.join("/", path.stream().skip(insideChild ? 1 : 0).toList());
  }

  private static Optional<Quake> quake(
      String id,
      Map<String, String> own,
      Map<String, Map<String, String>> origins,
      Map<String, Map<String, String>> magnitudes) {
    var origin = preferred(origins, own.get("preferredOriginID"));
    if (origin.isEmpty()) {
      return Optional.empty(); // Without an origin there is no time or place to report.
    }
    Map<String, String> where = origin.get();
    var magnitude =
        preferred(magnitudes, own.get("preferredMagnitudeID"))
            .filter(m -> m.containsKey("mag/value"))
            .map(m ->
                new Quake.Magnitude(
                    new BigDecimal(number(m, "mag/value")), m.getOrDefault("type", "")));
    try {
      return Optional.of(
          new Quake(
              id,
              Instant.parse(required(where, "time/value", id)),
              own.getOrDefault("description/text", ""),
              Double.parseDouble(required(where, "latitude/value", id)),
              Double.parseDouble(required(where, "longitude/value", id)),
              where.containsKey("depth/value")
                  // QuakeML depths are in metres.
                  ? OptionalDouble.of(Double.parseDouble(where.get("depth/value")) / 1000)
                  : OptionalDouble.empty(),
              magnitude,
              own.getOrDefault("type", "")));
    } catch (DateTimeParseException | NumberFormatException e) {
      throw new FeedParseException("Event " + id + " has an invalid value: " + e.getMessage(), e);
    }
  }

  private static String number(Map<String, String> values, String key) {
    String value = values.get(key);
    if (!value.matches("-?\\d+(\\.\\d+)?([eE]-?\\d{1,3})?")) {
      throw new FeedParseException("Not a number: " + value);
    }
    return value;
  }

  private static Optional<Map<String, String>> preferred(
      Map<String, Map<String, String>> candidates, String preferredId) {
    return Optional.ofNullable(candidates.get(preferredId))
        .or(() -> candidates.values().stream().findFirst());
  }

  private static String required(Map<String, String> values, String key, String id) {
    String value = values.get(key);
    if (value == null) {
      throw new FeedParseException("Event " + id + " has no " + key);
    }
    return value;
  }

  private static String publicId(StartElement element) {
    Attribute id = element.getAttributeByName(new QName("publicID"));
    return id == null ? "" : id.getValue();
  }

  private static boolean isBed(StartElement element, String name) {
    return element.getName().equals(new QName(BED, name));
  }
}
