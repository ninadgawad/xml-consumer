package com.ninadgawad.xmlconsumer.drug;

import java.time.LocalDate;
import java.util.Optional;

/** A search result: enough to pick a label and fetch it by its set ID. */
public record DrugListing(String setId, int version, String title, Optional<LocalDate> published) {}
