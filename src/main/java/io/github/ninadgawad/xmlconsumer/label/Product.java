package io.github.ninadgawad.xmlconsumer.label;

import java.util.List;
import java.util.Optional;

/** A product described by a label. A kit appears as itself followed by each of its parts. */
public record Product(
    String name,
    Optional<String> genericName,
    String productCode,
    String dosageForm,
    List<String> routes,
    List<Ingredient> ingredients) {

  public Product {
    routes = List.copyOf(routes);
    ingredients = List.copyOf(ingredients);
  }
}
