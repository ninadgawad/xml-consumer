package io.github.ninadgawad.xmlconsumer.alerts;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.SequencedMap;

/**
 * One active alert.
 *
 * <p>CAP lets the issuer add any number of named geocodes and parameters, so both are kept as maps
 * instead of fixed fields.
 */
public record WeatherAlert(
    String id,
    String event,
    String headline,
    String description,
    String status,
    Severity severity,
    Urgency urgency,
    Optional<OffsetDateTime> effective,
    Optional<OffsetDateTime> expires,
    String area,
    List<Coordinate> polygon,
    SequencedMap<String, List<String>> geocodes,
    SequencedMap<String, List<String>> parameters) {

  public WeatherAlert {
    polygon = List.copyOf(polygon);
  }

  /** CAP severity, ordered from most to least serious. */
  public enum Severity {
    EXTREME,
    SEVERE,
    MODERATE,
    MINOR,
    UNKNOWN
  }

  /** CAP urgency, ordered from most to least pressing. */
  public enum Urgency {
    IMMEDIATE,
    EXPECTED,
    FUTURE,
    PAST,
    UNKNOWN
  }

  /** A point of the warned area, in decimal degrees. */
  public record Coordinate(double latitude, double longitude) {}
}
