package io.github.ninadgawad.xmlconsumer.quakes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * One seismic event, described by its preferred origin and magnitude.
 *
 * @param type what kind of event, such as {@code earthquake} or {@code quarry blast}
 */
public record Quake(
    String id,
    Instant time,
    String place,
    double latitude,
    double longitude,
    OptionalDouble depthKm,
    Optional<Magnitude> magnitude,
    String type) {

  /** A magnitude and the scale it was measured on, for example 1.31 {@code ml}. */
  public record Magnitude(BigDecimal value, String scale) {}
}
