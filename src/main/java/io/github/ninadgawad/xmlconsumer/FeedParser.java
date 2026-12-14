package io.github.ninadgawad.xmlconsumer;

import io.github.ninadgawad.xmlconsumer.alerts.AlertParser;
import io.github.ninadgawad.xmlconsumer.label.LabelListingParser;
import io.github.ninadgawad.xmlconsumer.label.LabelParser;
import io.github.ninadgawad.xmlconsumer.metar.MetarParser;
import io.github.ninadgawad.xmlconsumer.quakes.QuakeParser;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Turns one XML feed into typed records.
 *
 * <p>Implementations are stateless and thread-safe. They never close the stream they are given.
 *
 * @param <T> the record type produced
 */
public sealed interface FeedParser<T>
    permits AlertParser, LabelParser, LabelListingParser, MetarParser, QuakeParser {

  /**
   * Reads a document, handing each record to {@code sink} as soon as it is complete.
   *
   * @throws FeedParseException if the document is malformed, unsafe or unexpected
   */
  void parse(InputStream in, Consumer<? super T> sink);

  /** Reads a whole document and returns its records. */
  default Stream<T> parse(InputStream in) {
    var items = new ArrayList<T>();
    parse(in, items::add);
    return items.stream();
  }
}
