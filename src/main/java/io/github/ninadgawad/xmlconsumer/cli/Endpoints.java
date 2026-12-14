package io.github.ninadgawad.xmlconsumer.cli;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;

/** The live feed URLs, with how long a cached copy of each stays useful. */
final class Endpoints {

  /** A URL and the oldest cached copy of it that is still acceptable. */
  record Endpoint(URI uri, Duration maxAge) {}

  private static final String DAILYMED = "https://dailymed.nlm.nih.gov/dailymed/services/v2/spls";
  private static final Duration LABEL_AGE = Duration.ofHours(24);
  private static final Duration LIVE_AGE = Duration.ofMinutes(5);

  private Endpoints() {}

  static Endpoint medicineSearch(Optional<String> name, int pageSize) {
    String query =
        name.map(n -> "drug_name=" + URLEncoder.encode(n, StandardCharsets.UTF_8) + "&").orElse("");
    return new Endpoint(
        URI.create(DAILYMED + ".xml?" + query + "pagesize=" + Math.min(pageSize, 100)), LIVE_AGE);
  }

  static Endpoint medicineLabel(String setId) {
    return new Endpoint(URI.create(DAILYMED + "/" + setId + ".xml"), LABEL_AGE);
  }

  static Endpoint alerts(Optional<String> area) {
    return new Endpoint(
        URI.create(
            "https://api.weather.gov/alerts/active.atom" + area.map(a -> "?area=" + a).orElse("")),
        LIVE_AGE);
  }

  static Endpoint quakes(Command.Window window) {
    Duration age =
        switch (window) {
          case HOUR, DAY -> LIVE_AGE;
          case WEEK, MONTH -> Duration.ofMinutes(15);
        };
    return new Endpoint(
        URI.create(
            "https://earthquake.usgs.gov/earthquakes/feed/v1.0/summary/all_"
                + window.name().toLowerCase(Locale.ROOT)
                + ".quakeml"),
        age);
  }

  static Endpoint metar(List<String> stations, OptionalInt hours) {
    return new Endpoint(
        URI.create(
            "https://aviationweather.gov/api/data/metar?format=xml&ids="
                + String.join(",", stations)
                + (hours.isPresent() ? "&hours=" + hours.getAsInt() : "")),
        LIVE_AGE);
  }
}
