package io.github.ninadgawad.xmlconsumer.label;

import io.github.ninadgawad.xmlconsumer.FeedParseException;
import io.github.ninadgawad.xmlconsumer.FeedParser;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import org.w3c.dom.Node;

/** Reads a page of DailyMed label search results. */
public final class LabelListingParser implements FeedParser<LabelListing> {

  private static final DateTimeFormatter PUBLISHED =
      DateTimeFormatter.ofPattern("MMM dd, yyyy", Locale.US);

  @Override
  public void parse(InputStream in, Consumer<? super LabelListing> sink) {
    var document = Dom.read(in);
    var dom = new Dom();
    if (dom.nodes(document, "/spls").isEmpty()) {
      throw new FeedParseException("Not a DailyMed label list: the root element is not <spls>");
    }
    for (Node spl : dom.nodes(document, "/spls/spl")) {
      String version = dom.text(spl, "spl_version");
      String published = dom.text(spl, "published_date");
      try {
        sink.accept(
            new LabelListing(
                dom.text(spl, "setid"),
                Integer.parseInt(version),
                dom.text(spl, "title"),
                published.isEmpty()
                    ? Optional.empty()
                    : Optional.of(LocalDate.parse(published, PUBLISHED))));
      } catch (NumberFormatException | DateTimeParseException e) {
        throw new FeedParseException("Unreadable search result: " + e.getMessage(), e);
      }
    }
  }
}
