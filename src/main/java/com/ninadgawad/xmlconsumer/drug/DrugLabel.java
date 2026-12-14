package com.ninadgawad.xmlconsumer.drug;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** The structured data of one drug label. */
public record DrugLabel(
    String setId,
    int version,
    Optional<LocalDate> effectiveDate,
    String documentType,
    String title,
    String labeler,
    List<Product> products) {

  public DrugLabel {
    products = List.copyOf(products);
  }
}
