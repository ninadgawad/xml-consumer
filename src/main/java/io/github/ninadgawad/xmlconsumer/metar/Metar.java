package io.github.ninadgawad.xmlconsumer.metar;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

/** One airport weather observation. Stations omit what they cannot measure. */
public record Metar(
    String station,
    Instant observed,
    Optional<BigDecimal> temperatureC,
    Optional<BigDecimal> dewpointC,
    Optional<WindDirection> windDirection,
    OptionalInt windSpeedKt,
    OptionalInt windGustKt,
    Optional<Visibility> visibility,
    Optional<BigDecimal> altimeterInHg,
    FlightCategory flightCategory,
    Optional<String> weather,
    List<CloudLayer> clouds,
    String rawText) {

  public Metar {
    clouds = List.copyOf(clouds);
  }

  /** Where the wind comes from: either a bearing or "variable". */
  public sealed interface WindDirection {

    /** A true bearing. */
    record Degrees(int value) implements WindDirection {}

    /** The direction is changing too much to report. */
    record Variable() implements WindDirection {}
  }

  /** Visibility in statute miles; {@code orMore} marks a reading such as {@code 10+}. */
  public record Visibility(BigDecimal statuteMiles, boolean orMore) {}

  /** A layer of cloud; the base is in feet above the ground. */
  public record CloudLayer(String cover, OptionalInt baseFeet) {}

  /** The FAA flying conditions, from best to worst. */
  public enum FlightCategory {
    VFR,
    MVFR,
    IFR,
    LIFR,
    UNKNOWN
  }
}
