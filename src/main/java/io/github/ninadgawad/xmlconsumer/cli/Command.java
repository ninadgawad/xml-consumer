package io.github.ninadgawad.xmlconsumer.cli;

import io.github.ninadgawad.xmlconsumer.alerts.WeatherAlert.Severity;
import io.github.ninadgawad.xmlconsumer.output.Format;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

/** A fully parsed and validated command line. */
sealed interface Command {

  /** Options that every command accepts. */
  record Common(Format format, boolean noCache, boolean verbose) {}

  Common common();

  record Medicine(
      Optional<String> name, Optional<String> setId, Optional<Path> file, int top, Common common)
      implements Command {}

  record Alerts(
      Optional<String> area,
      Optional<Severity> minimumSeverity,
      int top,
      Optional<Path> file,
      Common common)
      implements Command {}

  record Quakes(
      Window window,
      Optional<BigDecimal> minimumMagnitude,
      int top,
      boolean validate,
      Optional<Path> file,
      Common common)
      implements Command {}

  record Metars(List<String> stations, OptionalInt hours, Optional<Path> file, Common common)
      implements Command {}

  record All(Common common) implements Command {}

  record Bench(Optional<Path> file, Common common) implements Command {}

  /** Parses a file once in this JVM and reports the cost. Used by {@link Bench}. */
  record BenchWorker(Benchmark.Mode mode, Path file, Common common) implements Command {}

  record Help(Common common) implements Command {}

  record Version(Common common) implements Command {}

  /** The time span of a USGS summary feed. */
  enum Window {
    HOUR,
    DAY,
    WEEK,
    MONTH
  }
}
