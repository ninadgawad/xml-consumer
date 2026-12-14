package io.github.ninadgawad.xmlconsumer.cli;

import io.github.ninadgawad.xmlconsumer.alerts.WeatherAlert;
import io.github.ninadgawad.xmlconsumer.label.Ingredient;
import io.github.ninadgawad.xmlconsumer.label.Label;
import io.github.ninadgawad.xmlconsumer.label.LabelListing;
import io.github.ninadgawad.xmlconsumer.metar.Metar;
import io.github.ninadgawad.xmlconsumer.quakes.Quake;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.SequencedMap;
import java.util.stream.Collectors;

/** Chooses which fields of each record are shown. */
final class Views {

  private Views() {}

  static SequencedMap<String, Object> listing(LabelListing listing) {
    return row(
        "set_id", listing.setId(),
        "version", listing.version(),
        "published", listing.published(),
        "title", listing.title());
  }

  /** One row per ingredient. */
  static List<SequencedMap<String, Object>> ingredients(Label label) {
    return label.products().stream()
        .flatMap(product ->
            product.ingredients().stream()
                .map(i ->
                    row(
                        "product", product.name(),
                        "role", lower(i.role()),
                        "ingredient", i.name(),
                        "unii", i.unii(),
                        "strength", i.strength().map(Ingredient.Strength::toString))))
        .toList();
  }

  /** The whole label, nested, for JSON output. */
  static SequencedMap<String, Object> label(Label label) {
    var products =
        label.products().stream()
            .map(p ->
                row(
                    "name", p.name(),
                    "generic_name", p.genericName(),
                    "product_code", p.productCode(),
                    "dosage_form", p.dosageForm(),
                    "routes", p.routes(),
                    "ingredients", p.ingredients().stream().map(Views::ingredient).toList()))
            .toList();
    return row(
        "set_id", label.setId(),
        "version", label.version(),
        "effective_date", label.effectiveDate(),
        "document_type", label.documentType(),
        "title", label.title(),
        "labeler", label.labeler(),
        "products", products);
  }

  private static SequencedMap<String, Object> ingredient(Ingredient i) {
    return row(
        "name", i.name(),
        "unii", i.unii(),
        "role", lower(i.role()),
        "strength", i.strength().map(Ingredient.Strength::toString));
  }

  static SequencedMap<String, Object> alert(WeatherAlert alert) {
    return row(
        "severity", lower(alert.severity()),
        "urgency", lower(alert.urgency()),
        "event", alert.event(),
        "expires", alert.expires(),
        "area", alert.area());
  }

  static SequencedMap<String, Object> quake(Quake quake) {
    Optional<Double> depth =
        quake.depthKm().isPresent()
            ? Optional.of(Math.round(quake.depthKm().getAsDouble() * 10) / 10.0)
            : Optional.empty();
    return row(
        "time", quake.time(),
        "magnitude", quake.magnitude().map(Quake.Magnitude::value),
        "scale", quake.magnitude().map(Quake.Magnitude::scale),
        "depth_km", depth,
        "latitude", quake.latitude(),
        "longitude", quake.longitude(),
        "type", quake.type(),
        "place", quake.place());
  }

  static SequencedMap<String, Object> metar(Metar metar) {
    String clouds =
        metar.clouds().stream()
            .map(c ->
                c.baseFeet().isPresent() ? c.cover() + " " + c.baseFeet().getAsInt() : c.cover())
            .collect(Collectors.joining(", "));
    return row(
        "station", metar.station(),
        "observed", metar.observed(),
        "category", metar.flightCategory().name(),
        "temp_c", metar.temperatureC(),
        "dewpoint_c", metar.dewpointC(),
        "wind", wind(metar),
        "visibility_mi", metar.visibility().map(v -> v.statuteMiles() + (v.orMore() ? "+" : "")),
        "clouds", clouds,
        "weather", metar.weather());
  }

  private static String wind(Metar metar) {
    if (metar.windSpeedKt().isEmpty()) {
      return "";
    }
    String direction =
        metar
            .windDirection()
            .map(d ->
                switch (d) {
                  case Metar.WindDirection.Degrees(int degrees) -> "%03d".formatted(degrees);
                  case Metar.WindDirection.Variable() -> "VRB";
                })
            .orElse("---");
    String gust = metar.windGustKt().isPresent() ? "G" + metar.windGustKt().getAsInt() : "";
    return direction + " at " + metar.windSpeedKt().getAsInt() + gust + " kt";
  }

  private static String lower(Enum<?> value) {
    return value.name().toLowerCase(Locale.ROOT);
  }

  /** Builds an ordered map from alternating keys and values. */
  static SequencedMap<String, Object> row(Object... pairs) {
    var row = new LinkedHashMap<String, Object>();
    for (int i = 0; i < pairs.length; i += 2) {
      row.put((String) pairs[i], pairs[i + 1]);
    }
    return row;
  }
}
