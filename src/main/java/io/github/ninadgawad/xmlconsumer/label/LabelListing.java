package io.github.ninadgawad.xmlconsumer.label;

import java.time.LocalDate;
import java.util.Optional;

/** A search result: enough to pick a label and fetch it by its set ID. */
public record LabelListing(
    String setId, int version, String title, Optional<LocalDate> published) {}
