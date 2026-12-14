package io.github.ninadgawad.xmlconsumer.label;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** The structured data of one medicine label. */
public record Label(
    String setId,
    int version,
    Optional<LocalDate> effectiveDate,
    String documentType,
    String title,
    String labeler,
    List<Product> products) {

  public Label {
    products = List.copyOf(products);
  }
}
